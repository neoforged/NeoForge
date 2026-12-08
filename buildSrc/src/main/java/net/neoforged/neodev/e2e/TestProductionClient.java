package net.neoforged.neodev.e2e;

import java.io.File;
import java.time.Duration;
import java.time.temporal.ChronoUnit;
import javax.inject.Inject;
import org.gradle.api.GradleException;
import org.gradle.process.ExecOperations;

/**
 * Runs a production client using {@link RunProductionClient} and passes the environment variable
 * to enable the {@link net.neoforged.neoforge.common.util.SelfTest self test}.
 * <p>
 * Once the client exits, it validates that the self-test file was created, indicating the client successfully
 * launched and started ticking.
 */
public abstract class TestProductionClient extends RunProductionClient {
    @Inject
    public TestProductionClient(ExecOperations execOperations) {
        super(execOperations);

        getTimeout().set(Duration.of(5, ChronoUnit.MINUTES));
    }

    @Override
    public void exec() {
        var selfTestReport = new File(getTemporaryDir(), "client_self_test.txt");
        selfTestReport.delete();

        environment("NEOFORGE_CLIENT_SELFTEST", selfTestReport.getAbsolutePath());
        systemProperty("renderpearl.vulkan.allowcpudevice", true);

        super.exec();

        if (!selfTestReport.exists()) {
            throw new GradleException("Missing self test report file after running client: " + selfTestReport);
        }
    }
}
