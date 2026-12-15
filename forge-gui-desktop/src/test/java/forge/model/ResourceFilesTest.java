package forge.model;

import forge.net.TestUtils;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import java.util.ArrayList;
import java.util.List;

import static org.testng.Assert.assertTrue;

/**
 * Guards against a build running with a res folder that does not match it. The code asks the res
 * folder for things by name, and a missing one used to surface as a NullPointerException at startup
 * (a deployed jar that was newer than the res/formats next to it).
 */
public class ResourceFilesTest {
    @BeforeClass
    public void init() {
        TestUtils.ensureFModelInitialized();
    }

    @Test
    public void haveEveryFormatTheStartupLooksUp() {
        final List<String> missing = new ArrayList<>();
        for (final String name : FModel.STARTUP_FORMATS) {
            if (FModel.getFormats().get(name) == null) {
                missing.add(name);
            }
        }
        assertTrue(missing.isEmpty(), "res/formats has no format named " + missing);
    }
}
