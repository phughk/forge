#!/bin/zsh

INSTALL_DIR="/Applications/forge-installer-2.0.15-SNAPSHOT"

echo "Building project..."
mvn clean install -DskipTests

# Exit if build fails
if [ $? -ne 0 ]; then
  echo "Maven build FAILED!"
  exit 1
fi

echo "Build successful. Syncing resources and deploying JARs..."

# --- Sync every res/ folder the repo ships.
# The jars and res/ are one version: a new jar next to an old res/formats crashes at startup
# ("duelCommander is null"). Folders that only exist in the install (cdn_uuid, user data) are
# left alone because we only visit folders that exist in the repo.
echo "Syncing res/ folders from the repo..."
for src in forge-gui/res/*/; do
  name=${src:t}
  # Skip folders a user fills in the install itself.
  case "$name" in
    cdn_uuid|pics|db|cache|preferences) continue ;;
  esac
  mkdir -p "$INSTALL_DIR/res/$name"
  rsync -a --delete "$src" "$INSTALL_DIR/res/$name/"
done
# Top-level files of res/ (howto.txt and similar)
rsync -a --exclude='*/' forge-gui/res/ "$INSTALL_DIR/res/"

# Check the sync: every repo folder must now match the install, or stop before the launcher changes.
echo "Verifying res/ matches the repo..."
for src in forge-gui/res/*/; do
  name=${src:t}
  case "$name" in
    cdn_uuid|pics|db|cache|preferences) continue ;;
  esac
  if ! diff -rq "$src" "$INSTALL_DIR/res/$name/" > /dev/null; then
    echo "ERROR: res/$name differs from the repo after syncing."
    exit 1
  fi
done

echo "Deploying JARs and updating launchers..."

# --- Handle Desktop JAR ---

# 1. Find the new desktop JAR file (using zsh glob)
setopt local_options nullglob
DESKTOP_JAR_PATH=(forge-gui-desktop/target/forge-gui-desktop-*-jar-with-dependencies.jar)
if [ ${#DESKTOP_JAR_PATH[@]} -ne 1 ]; then
    echo "ERROR: Expected exactly one new desktop JAR in target/"
    exit 1
fi

# 2. Get just the filename (zsh basename)
DESKTOP_JAR_NAME=${DESKTOP_JAR_PATH:t}
echo "New Desktop JAR: $DESKTOP_JAR_NAME"

# 3. Copy new JAR to install dir
cp "$DESKTOP_JAR_PATH" "$INSTALL_DIR/$DESKTOP_JAR_NAME"

# 4. Update the launcher script to use the new JAR name
# This replaces the old .jar file with the new one.
sed -i.bak "s/forge-gui-desktop-.*-jar-with-dependencies.jar/$DESKTOP_JAR_NAME/g" "$INSTALL_DIR/forge.sh"

# 5. Remove any *other* old desktop JARs (but not the one we just copied)
find "$INSTALL_DIR" -name "forge-gui-desktop-*-jar-with-dependencies.jar" -not -name "$DESKTOP_JAR_NAME" -delete


# --- Handle Mobile/Adventure JAR ---

# 1. Find the new mobile JAR
setopt local_options nullglob
MOBILE_JAR_PATH=(forge-gui-mobile-dev/target/forge-gui-mobile-dev-*-jar-with-dependencies.jar)
if [ ${#MOBILE_JAR_PATH[@]} -ne 1 ]; then
    echo "ERROR: Expected exactly one new mobile JAR in target/"
    exit 1
fi

# 2. Get just the filename
MOBILE_JAR_NAME=${MOBILE_JAR_PATH:t}
echo "New Mobile JAR: $MOBILE_JAR_NAME"

# 3. Copy new JAR to install dir
cp "$MOBILE_JAR_PATH" "$INSTALL_DIR/$MOBILE_JAR_NAME"

# 4. Update the launcher script
sed -i.bak "s/forge-gui-mobile-dev-.*-jar-with-dependencies.jar/$MOBILE_JAR_NAME/g" "$INSTALL_DIR/forge-adventure.sh"

# 5. Remove any *other* old mobile JARs
find "$INSTALL_DIR" -name "forge-gui-mobile-dev-*-jar-with-dependencies.jar" -not -name "$MOBILE_JAR_NAME" -delete


# --- Cleanup ---
echo "Cleaning up backup files..."
rm -f "$INSTALL_DIR"/*.bak

echo "Done. $INSTALL_DIR is fully updated."

