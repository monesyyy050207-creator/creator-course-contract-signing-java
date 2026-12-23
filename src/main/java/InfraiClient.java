import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class InfraiClient {
    private final ServiceConfig config;
    private final HttpClient http;

    public InfraiClient(ServiceConfig config) {
        this.config = config;
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    }

    public void createBucket() throws IOException, InterruptedException {
        request("POST", "/v1/storage/bucket/create", "{\"name\":\"" + json(config.bucket()) + "\"}");
    }

    public void deleteStoredPdf() throws IOException, InterruptedException {
        request("DELETE", "/v1/storage/object/delete/" + config.bucket() + "/" + config.objectKey(), "");
    }

    public void deleteBucket() throws IOException, InterruptedException {
        request("DELETE", "/v1/storage/bucket/delete/" + config.bucket(), "");
    }

    public String signPdf(byte[] pdf, String certificatePem, String privateKeyPem) throws IOException, InterruptedException {
        String body = "{\"pdf\":\"" + encoded(pdf) + "\",\"cert_pem\":\"" + json(certificatePem)
                + "\",\"key_pem\":\"" + json(privateKeyPem) + "\",\"reason\":\"Course agreement\",\"location\":\"Online classroom\"}";
        return request("POST", "/v1/pdf/sign", body);
    }

    public byte[] readSignedPdf(String signatureResponse) throws IOException, InterruptedException {
        Matcher match = Pattern.compile("\\\"url\\\"\\s*:\\s*\\\"([^\\\"]+)\\\"").matcher(signatureResponse);
        if (!match.find()) throw new IOException("The signed document response has no URL");
        String url = match.group(1).replace("\\/", "/");
        if (url.startsWith("data:application/pdf;base64,")) {
            return Base64.getDecoder().decode(url.substring(url.indexOf(',') + 1));
        }
        HttpRequest download = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(30)).GET().build();
        HttpResponse<byte[]> response = http.send(download, HttpResponse.BodyHandlers.ofByteArray());
        if (response.statusCode() != 200 || response.body().length == 0) {
            throw new IOException("Cannot download signed PDF: HTTP " + response.statusCode());
        }
        return response.body();
    }

    public String storeSignedPdf(byte[] signedPdf) throws IOException, InterruptedException {
        return request("PUT", "/v1/storage/object/put/" + config.bucket() + "/" + config.objectKey(),
                "{\"data_base64\":\"" + encoded(signedPdf) + "\"}");
    }

    public String presignDownload() throws IOException, InterruptedException {
        return request("POST", "/v1/storage/object/presign/" + config.bucket() + "/" + config.objectKey(),
                "{\"op\":\"get\",\"expires_seconds\":900,\"response_disposition\":\"attachment\"}");
    }

    private String request(String method, String path, String body) throws IOException, InterruptedException {
        HttpRequest.Builder builder = HttpRequest.newBuilder(config.baseUrl().resolve(path))
                .timeout(Duration.ofSeconds(30)).header("Authorization", "Bearer " + config.apiKey())
                .header("Content-Type", "application/json");
        HttpRequest request = builder.method(method, HttpRequest.BodyPublishers.ofString(body)).build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        String envelope = response.body();
        if (!isOk(envelope)) throw new IllegalStateException("Infrai request rejected: " + error(envelope));
        return envelope;
    }

    private static boolean isOk(String json) { return json.contains("\"ok\":true") || json.contains("\"ok\": true"); }
    private static String error(String json) {
        Matcher m = Pattern.compile("\\\"message\\\"\\s*:\\s*\\\"([^\\\"]+)\\\"").matcher(json);
        return m.find() ? m.group(1) : "request was not accepted";
    }
    private static String encoded(byte[] data) { return Base64.getEncoder().encodeToString(data); }
    private static String json(String value) { return value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n"); }
}
