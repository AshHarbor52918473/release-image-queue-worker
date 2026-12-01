package education.devtools;

import education.devtools.batch.ReleaseImageBatch;
import education.devtools.config.InfraiProperties;
import education.devtools.infrai.InfraiHttpGateway;

public final class DeveloperToolsImageService {
    public static void main(String[] args) {
        InfraiProperties properties = InfraiProperties.fromEnvironment();
        ReleaseImageBatch service = new ReleaseImageBatch(new InfraiHttpGateway(properties), properties);
        ReleaseImageBatch.BatchReport report = service.runOnce();
        System.out.println("Claimed " + report.claimed() + " release images");
        report.diagnostics().forEach(diagnostic -> System.out.printf(
                "%s %s %s image=%s%n", diagnostic.buildId(), diagnostic.release(),
                diagnostic.state(), diagnostic.imageId()));
    }
}
