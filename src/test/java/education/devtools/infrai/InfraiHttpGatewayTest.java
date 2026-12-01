package education.devtools.infrai;

import com.sun.net.httpserver.HttpServer;
import education.devtools.config.InfraiProperties;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;

public final class InfraiHttpGatewayTest {
    public static void main(String[] args) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/queue/consume", exchange -> {
            byte[] response = ("{\"ok\":true,\"data\":{\"items\":[{\"message_id\":\"msg-1\","
                    + "\"payload\":{\"image\":\"img-1\",\"build_id\":\"build-17\",\"release\":\"release-1\"},"
                    + "\"receipt_handle\":\"receipt-1\",\"receive_count\":1}],\"next_cursor\":null}}")
                    .getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, response.length);
            try (var output = exchange.getResponseBody()) {
                output.write(response);
            }
        });
        server.createContext("/v1/image/resize", exchange -> {
            String request = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            boolean valid = request.contains("\"image\":{\"image_id\":\"pim_12345678901234567890\"}");
            byte[] response = (valid
                    ? "{\"ok\":true,\"data\":{\"image_id\":\"pim_09876543210987654321\"}}"
                    : "{\"ok\":false,\"error\":{\"code\":\"INVALID_ARGUMENT\",\"message\":\"Expected ImageRef\"}}")
                    .getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(valid ? 200 : 400, response.length);
            try (var output = exchange.getResponseBody()) {
                output.write(response);
            }
        });
        server.start();
        try {
            var properties = new InfraiProperties(
                    URI.create("http://127.0.0.1:" + server.getAddress().getPort()),
                    "test-key", "release-images", 1, 1280, 720);
            var actual = new InfraiHttpGateway(properties).consume(1, 60);
            var expected = List.of(new InfraiGateway.QueuedImage("msg-1", "img-1", "build-17", "release-1"));
            if (!actual.equals(expected)) throw new AssertionError("Expected queue payload to produce a claimed image: " + actual);
            var resized = new InfraiHttpGateway(properties).resize("pim_12345678901234567890", 1280, 720, "request-1");
            if (!resized.equals(new InfraiGateway.ProcessedImage("pim_09876543210987654321", "request-1"))) {
                throw new AssertionError("Expected resize image_id: " + resized);
            }
            System.out.println("InfraiHttpGatewayTest passed");
        } finally {
            server.stop(0);
        }
    }
}
