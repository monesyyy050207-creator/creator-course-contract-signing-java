public final class ContractSigningApplication {
    public static void main(String[] args) throws Exception {
        ServiceConfig config = ServiceConfig.fromEnvironment();
        ContractSigningService service = new ContractSigningService(new InfraiClient(config));
        String cert = System.getenv().getOrDefault("SIGNING_CERT_PEM", "course certificate");
        String key = System.getenv().getOrDefault("SIGNING_KEY_PEM", "course private key");
        ContractSigningService.SignedContract result = service.deliver(minimalPdf(), cert, key);
        System.out.println("Signed contract is stored at " + config.bucket() + "/" + config.objectKey());
        System.out.println("Expiring download response: " + result.downloadResponse());
    }

    private static byte[] minimalPdf() {
        return "%PDF-1.4\n1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n"
                .concat("2 0 obj\n<< /Type /Pages /Kids [] /Count 0 >>\nendobj\n")
                .concat("trailer\n<< /Root 1 0 R >>\n%%EOF\n")
                .getBytes(java.nio.charset.StandardCharsets.US_ASCII);
    }
}
