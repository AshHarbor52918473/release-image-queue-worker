package education.devtools.batch;

import education.devtools.config.InfraiProperties;
import education.devtools.infrai.InfraiGateway;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;

public final class ReleaseImageBatchTest {
    public static void main(String[] args) {
        RecordingGateway gateway = new RecordingGateway();
        InfraiProperties properties = new InfraiProperties(URI.create("https://example.test"), "test-key", "release-images", 2, 1280, 720);

        ReleaseImageBatch.BatchReport report = new ReleaseImageBatch(gateway, properties).runOnce();

        require(report.claimed() == 2, "two queued build images should be claimed");
        require(report.diagnostics().stream().allMatch(d -> d.state().equals("READY")), "processed releases should be ready");
        require(report.diagnostics().get(0).buildId().equals("build-17"), "diagnostics should be sorted for stable output");
        require(gateway.requestIds.equals(List.of("release-image-msg-b", "release-image-msg-a"))
                        || gateway.requestIds.equals(List.of("release-image-msg-a", "release-image-msg-b")),
                "each write should use the queue message as its stable request identity");
        System.out.println("ReleaseImageBatchTest passed");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static final class RecordingGateway implements InfraiGateway {
        private final List<String> requestIds = new ArrayList<>();

        @Override
        public List<QueuedImage> consume(int maxMessages, int visibilityTimeout) {
            require(maxMessages == 2 && visibilityTimeout == 60, "batch policy should pace queue claims");
            return List.of(
                    new QueuedImage("msg-a", "image-a", "build-21", "course-player-2.4"),
                    new QueuedImage("msg-b", "image-b", "build-17", "authoring-kit-5.1"));
        }

        @Override
        public synchronized ProcessedImage resize(String image, int width, int height, String requestId) {
            require(width == 1280 && height == 720, "release cards should use the configured dimensions");
            requestIds.add(requestId);
            return new ProcessedImage("processed-" + image, requestId);
        }
    }
}
