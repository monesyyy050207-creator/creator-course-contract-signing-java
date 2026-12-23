import java.io.IOException;

public final class ContractSigningServiceTest {
    public static void main(String[] args) throws Exception {
        RecordingClient client = new RecordingClient();
        ContractSigningService.SignedContract result = new ContractSigningService(client).deliver(
                "pdf bytes".getBytes(), "certificate", "private key");
        assert client.calls.equals("bucket,sign,put,presign") : client.calls;
        assert java.util.Arrays.equals(client.storedPdf, "signed pdf bytes".getBytes()) : "Unsigned PDF was stored";
        assert result.downloadResponse().contains("download") : result;
        for (String stage : new String[]{"sign", "put", "presign"}) {
            RecordingClient failing = new RecordingClient();
            failing.failAt = stage;
            try {
                new ContractSigningService(failing).deliver("pdf bytes".getBytes(), "cert", "key");
                throw new AssertionError("Expected failure at " + stage);
            } catch (IllegalStateException expected) {
                assert expected.getMessage().equals(stage);
            }
            String expected = switch (stage) {
                case "sign" -> "bucket,sign,deleteBucket";
                case "put" -> "bucket,sign,put,deleteObject,deleteBucket";
                default -> "bucket,sign,put,presign,deleteObject,deleteBucket";
            };
            assert failing.calls.equals(expected) : failing.calls;
        }
        System.out.println("Contract decision test passed: signing precedes storage and delivery");
    }

    private static final class RecordingClient extends InfraiClient {
        private byte[] storedPdf;
        private String calls = "";
        private String failAt = "";
        RecordingClient() { super(new ServiceConfig("test", java.net.URI.create("http://localhost"), "bucket", "key")); }
        private void add(String name) { calls += (calls.isEmpty() ? "" : ",") + name; if (name.equals(failAt)) throw new IllegalStateException(name); }
        @Override public void deleteStoredPdf() { add("deleteObject"); }
        @Override public void deleteBucket() { add("deleteBucket"); }
        @Override public void createBucket() { add("bucket"); }
        @Override public String signPdf(byte[] p, String c, String k) { add("sign"); return "{\"ok\":true,\"data\":{\"url\":\"data:application/pdf;base64,c2lnbmVkIHBkZiBieXRlcw==\"}}"; }
        @Override public String storeSignedPdf(byte[] p) { add("put"); storedPdf = p.clone(); return "stored"; }
        @Override public String presignDownload() { add("presign"); return "download"; }
    }
}
