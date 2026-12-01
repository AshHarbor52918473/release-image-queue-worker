package education.devtools.infrai;

import java.util.List;

public interface InfraiGateway {
    List<QueuedImage> consume(int maxMessages, int visibilityTimeout);
    ProcessedImage resize(String image, int width, int height, String requestId);

    record QueuedImage(String messageId, String image, String buildId, String release) {}
    record ProcessedImage(String imageId, String requestId) {}
}
