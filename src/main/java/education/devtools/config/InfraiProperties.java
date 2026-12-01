package education.devtools.config;

import java.net.URI;

public record InfraiProperties(URI baseUrl, String apiKey, String queue, int batchSize, int width, int height) {
    public static InfraiProperties fromEnvironment() {
        String key = System.getenv("INFRAI_API_KEY");
        if (key == null || key.isBlank()) {
            throw new IllegalStateException("Set INFRAI_API_KEY before starting the service");
        }
        return new InfraiProperties(
                URI.create(System.getenv().getOrDefault("INFRAI_BASE_URL", "https://api.infrai.cc")),
                key,
                System.getenv().getOrDefault("INFRAI_QUEUE", "release-images"),
                integerSetting("BATCH_SIZE", 5),
                integerSetting("IMAGE_WIDTH", 1280),
                integerSetting("IMAGE_HEIGHT", 720));
    }

    private static int integerSetting(String name, int fallback) {
        String value = System.getenv(name);
        return value == null ? fallback : Integer.parseInt(value);
    }
}
