package education.devtools.batch;

import education.devtools.config.InfraiProperties;
import education.devtools.infrai.InfraiGateway;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public final class ReleaseImageBatch {
    private final InfraiGateway gateway;
    private final InfraiProperties properties;

    public ReleaseImageBatch(InfraiGateway gateway, InfraiProperties properties) {
        this.gateway = gateway;
        this.properties = properties;
    }

    public BatchReport runOnce() {
        List<InfraiGateway.QueuedImage> backlog = gateway.consume(properties.batchSize(), 60);
        List<CompletableFuture<BuildDiagnostic>> jobs = backlog.stream()
                .map(item -> CompletableFuture.supplyAsync(() -> process(item)))
                .toList();
        List<BuildDiagnostic> diagnostics = jobs.stream()
                .map(CompletableFuture::join)
                .sorted(Comparator.comparing(BuildDiagnostic::buildId))
                .toList();
        return new BatchReport(backlog.size(), diagnostics);
    }

    private BuildDiagnostic process(InfraiGateway.QueuedImage item) {
        String requestId = "release-image-" + item.messageId();
        InfraiGateway.ProcessedImage output = gateway.resize(
                item.image(), properties.width(), properties.height(), requestId);
        return new BuildDiagnostic(item.buildId(), item.release(), output.imageId(), "READY");
    }

    public record BuildDiagnostic(String buildId, String release, String imageId, String state) {}
    public record BatchReport(int claimed, List<BuildDiagnostic> diagnostics) {}
}
