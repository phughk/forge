#!/bin/zsh
# Builds the Android APK and installs it on a connected device.
# Run from the repo root, like install-local.sh.
#
#   ./install-local-android.sh            build the dev APK, install if a device is connected
#   ./install-local-android.sh --desktop  run install-local.sh (desktop) first
#   ./install-local-android.sh --no-adb   build only
#
# The build is optimised like a release (ProGuard shrink/obfuscate, D8, zipalign, not debuggable).
# Only the signature differs: uber-apk-signer signs with its bundled debug key, so the APK is
# self-signed, not store-signed. It cannot update a store install.
#
# PROFILE overrides the Maven profile. The default android-dev-build installs next to the store
# app as "Forge (dev)". android-test-build uses the real app id. android-release-build needs
# forge-gui-android/forge.keystore, which only CI has.

PROFILE=${PROFILE:-android-dev-build}
PLUGIN_VERSION=4.6.2
PLUGIN_DIR="$HOME/.m2/repository/com/simpligility/maven/plugins/android-maven-plugin/$PLUGIN_VERSION"
PLUGIN_URL="https://github.com/Card-Forge/android-maven-plugin/releases/download/$PLUGIN_VERSION"

DO_DESKTOP=0
DO_ADB=1
for arg in "$@"; do
  case "$arg" in
    --desktop) DO_DESKTOP=1 ;;
    --no-adb) DO_ADB=0 ;;
    *) echo "Unknown option: $arg"; exit 1 ;;
  esac
done

cd "${0:A:h}" || exit 1

if [ $DO_DESKTOP -eq 1 ]; then
  if [ ! -x ./install-local.sh ]; then
    echo "ERROR: ./install-local.sh not found next to this script."
    exit 1
  fi
  ./install-local.sh || exit 1
fi

# --- JDK ---
# The Android build runs ProGuard 7.6, which cannot read class files newer than JDK 23. CI uses 17.
jdk_major() { "$1" -version 2>&1 | sed -n '1s/.*version "\([0-9]*\).*/\1/p'; }
JDK_OK=0
if [ -n "$JAVA_HOME" ] && [ -x "$JAVA_HOME/bin/java" ]; then
  JAVA_BIN="$JAVA_HOME/bin/java"
else
  JAVA_BIN=$(command -v java)
fi
MAJOR=$(jdk_major "$JAVA_BIN")
if [ -n "$MAJOR" ] && [ "$MAJOR" -ge 17 ] && [ "$MAJOR" -le 23 ]; then
  JDK_OK=1
elif command -v mise > /dev/null; then
  MISE_JDK=$(mise where java@temurin-17 2>/dev/null)
  if [ -n "$MISE_JDK" ] && [ -x "$MISE_JDK/bin/java" ]; then
    export JAVA_HOME="$MISE_JDK"
    export PATH="$JAVA_HOME/bin:$PATH"
    JDK_OK=1
  fi
fi
if [ $JDK_OK -eq 0 ]; then
  echo "ERROR: the Android build needs a JDK 17 to 23 (found ${MAJOR:-none}). Set JAVA_HOME, or: mise install java@temurin-17"
  exit 1
fi
echo "JDK: $JAVA_HOME ($(java -version 2>&1 | head -1))"

# --- Android SDK ---
SDK=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Library/Android/sdk}}
if [ ! -d "$SDK/build-tools" ] || [ ! -d "$SDK/platforms" ]; then
  echo "ERROR: Android SDK not found at $SDK. Set ANDROID_HOME."
  exit 1
fi

# The POM pins build-tools/platform 35, which CI installs. Use what this machine has.
setopt local_options nullglob
BUILD_TOOLS=${$(print -l "$SDK"/build-tools/*(:t) | sort -V | tail -1)}
PLATFORM=${$(print -l "$SDK"/platforms/android-<->(:t) | sort -V | tail -1)#android-}
if [ -z "$BUILD_TOOLS" ] || [ -z "$PLATFORM" ]; then
  echo "ERROR: no build-tools or numbered android-N platform under $SDK."
  exit 1
fi
echo "Android SDK: $SDK (build-tools $BUILD_TOOLS, platform $PLATFORM)"

# --- android-maven-plugin: Card-Forge's fork is not on Maven Central ---
if [ ! -f "$PLUGIN_DIR/android-maven-plugin-$PLUGIN_VERSION.jar" ]; then
  echo "Installing android-maven-plugin $PLUGIN_VERSION from Card-Forge..."
  mkdir -p "$PLUGIN_DIR"
  for ext in jar pom; do
    curl -fL -o "$PLUGIN_DIR/android-maven-plugin-$PLUGIN_VERSION.$ext" \
      "$PLUGIN_URL/android-maven-plugin-$PLUGIN_VERSION.$ext" || {
        echo "ERROR: could not download android-maven-plugin-$PLUGIN_VERSION.$ext"
        rm -rf "$PLUGIN_DIR"
        exit 1
      }
  done
fi

# --- Build ---
# -am builds the modules Android depends on; the other modules are not touched.
echo "Building Android APK ($PROFILE)..."
mvn -B -P "$PROFILE" -pl forge-gui-android -am clean verify -Dmaven.test.skip=true \
  -Dandroid.sdk.path="$SDK" \
  -Dandroid.buildToolsVersion="$BUILD_TOOLS" \
  -DandroidBuildTools="$BUILD_TOOLS" \
  -DandroidPlatform="$PLATFORM"
if [ $? -ne 0 ]; then
  echo "Maven build FAILED!"
  exit 1
fi

# uber-apk-signer writes *-aligned-debugSigned.apk next to the unsigned one.
APKS=(forge-gui-android/target/*-aligned-debugSigned.apk forge-gui-android/target/*-signed-aligned.apk)
if [ ${#APKS[@]} -ne 1 ]; then
  echo "ERROR: expected exactly one signed APK in forge-gui-android/target/, found ${#APKS[@]}"
  exit 1
fi
APK=$APKS[1]
echo "Built: $APK"

# --- Install ---
if [ $DO_ADB -eq 0 ]; then
  echo "Done. Skipping adb install."
  exit 0
fi

ADB="$SDK/platform-tools/adb"
if [ ! -x "$ADB" ]; then
  echo "Done. adb not found at $ADB, install $APK by hand."
  exit 0
fi

DEVICES=("${(@f)$("$ADB" devices | awk 'NR>1 && $2=="device" {print $1}')}")
DEVICES=(${DEVICES:#})
if [ ${#DEVICES[@]} -eq 0 ]; then
  echo "Done. No device connected, install $APK by hand."
  exit 0
fi
TARGET=${ANDROID_SERIAL:-${DEVICES[1]}}
if [ ${#DEVICES[@]} -gt 1 ] && [ -z "$ANDROID_SERIAL" ]; then
  echo "Done. ${#DEVICES[@]} devices connected (${DEVICES[*]}), set ANDROID_SERIAL to pick one."
  exit 0
fi

echo "Installing on $TARGET..."
"$ADB" -s "$TARGET" install -r "$APK" || exit 1
echo "Done."
