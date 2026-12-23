import java.net.URI;

public record ServiceConfig(String apiKey, URI baseUrl, String bucket, String objectKey) {
    public static ServiceConfig fromEnvironment() {
        String key = System.getenv("INFRAI_API_KEY");
        if (key == null || key.isBlank()) {
            throw new IllegalStateException("INFRAI_API_KEY is required");
        }
        String bucket = System.getenv().getOrDefault("CONTRACT_BUCKET", "creator-contracts");
        String objectKey = System.getenv().getOrDefault("CONTRACT_KEY", "course-creator/contract-signed.pdf");
        return new ServiceConfig(key, URI.create("https://api.infrai.cc"), bucket, objectKey);
    }
}
