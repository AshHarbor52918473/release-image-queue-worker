package education.devtools.infrai;

import education.devtools.config.InfraiProperties;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class InfraiHttpGateway implements InfraiGateway {
    private static final Pattern MESSAGE = Pattern.compile("\\{[^{}]*\\\"message_id\\\"\\s*:\\s*\\\"([^\\\"]+)\\\"[^{}]*\\\"payload\\\"\\s*:\\s*\\{([^{}]+)}[^{}]*}");
    private final HttpClient http;
    private final InfraiProperties properties;

    public InfraiHttpGateway(InfraiProperties properties) {
        this(properties, HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build());
    }

    InfraiHttpGateway(InfraiProperties properties, HttpClient http) {
        this.properties = properties;
        this.http = http;
    }

    @Override
    public List<QueuedImage> consume(int maxMessages, int visibilityTimeout) {
        String body = "{\"queue\":\"" + escape(properties.queue()) + "\",\"max_messages\":" + maxMessages
                + ",\"visibility_timeout\":" + visibilityTimeout + "}";
        String data = post("/v1/queue/consume", body, null);
        List<QueuedImage> result = new ArrayList<>();
        Matcher matcher = MESSAGE.matcher(data);
        while (matcher.find()) {
            String messageBody = matcher.group(2);
            result.add(new QueuedImage(matcher.group(1), value(messageBody, "image"),
                    value(messageBody, "build_id"), value(messageBody, "release")));
        }
        return result;
    }

    @Override
    public ProcessedImage resize(String image, int width, int height, String requestId) {
        String body = "{\"image\":{\"image_id\":\"" + escape(image) + "\"},\"width\":" + width
                + ",\"height\":" + height + ",\"fit\":\"contain\",\"enlarge\":false,"
                + "\"format\":\"png\",\"store\":true}";
        String data = post("/v1/image/resize", body, requestId);
        return new ProcessedImage(value(data, "image_id"), requestId);
    }

    private String post(String path, String body, String requestId) {
        for (int attempt = 0; attempt < 4; attempt++) {
            HttpRequest.Builder builder = HttpRequest.newBuilder(properties.baseUrl().resolve(path))
                    .timeout(Duration.ofSeconds(45))
                    .header("Authorization", "Bearer " + properties.apiKey())
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body));
            if (requestId != null) builder.header("Idempotency-Key", requestId);
            HttpResponse<String> response;
            try {
                response = http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
            } catch (IOException e) {
                throw new IllegalStateException("Could not reach Infrai", e);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted while calling Infrai", e);
            }

            String envelope = response.body();
            boolean ok = booleanValue(envelope, "ok");
            if (!ok) {
                String code = value(envelope, "code");
                if (response.statusCode() == 429 && attempt < 3) {
                    pause(retryDelay(response, attempt));
                    continue;
                }
                throw new InfraiException(code, value(envelope, "message"), response.statusCode());
            }
            if (response.statusCode() >= 500) {
                throw new IllegalStateException("Infrai transport response " + response.statusCode());
            }
            return objectValue(envelope, "data");
        }
        throw new IllegalStateException("Retry budget exhausted");
    }

    private static Duration retryDelay(HttpResponse<?> response, int attempt) {
        return response.headers().firstValue("Retry-After")
                .map(value -> Duration.ofSeconds(Long.parseLong(value)))
                .orElse(Duration.ofMillis(250L << attempt));
    }

    private static void pause(Duration duration) {
        try {
            Thread.sleep(duration.toMillis());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted during backoff", e);
        }
    }

    private static boolean booleanValue(String json, String key) {
        return Pattern.compile("\\\"" + key + "\\\"\\s*:\\s*(true|false)").matcher(json).find()
                && Pattern.compile("\\\"" + key + "\\\"\\s*:\\s*true").matcher(json).find();
    }

    private static String value(String json, String key) {
        Matcher matcher = Pattern.compile("\\\"" + key + "\\\"\\s*:\\s*\\\"((?:\\\\.|[^\\\"])*)\\\"").matcher(json);
        if (!matcher.find()) throw new IllegalArgumentException("Missing JSON field: " + key);
        return matcher.group(1).replace("\\\\\"", "\"").replace("\\\\\\\\", "\\");
    }

    private static String objectValue(String json, String key) {
        Matcher start = Pattern.compile("\\\"" + key + "\\\"\\s*:\\s*").matcher(json);
        if (!start.find()) throw new IllegalArgumentException("Missing JSON field: " + key);
        int from = start.end();
        return json.substring(from, json.lastIndexOf('}'));
    }

    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
