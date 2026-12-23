import java.io.IOException;

public final class ContractSigningService {
    private final InfraiClient infrai;

    public ContractSigningService(InfraiClient infrai) { this.infrai = infrai; }

    public SignedContract deliver(byte[] unsignedPdf, String certificatePem, String privateKeyPem)
            throws IOException, InterruptedException {
        infrai.createBucket();
        boolean storageAttempted = false;
        try {
            String signature = infrai.signPdf(unsignedPdf, certificatePem, privateKeyPem);
            if (signature.isBlank()) throw new IllegalStateException("The signed document response is empty");
            byte[] signedPdf = infrai.readSignedPdf(signature);
            storageAttempted = true;
            infrai.storeSignedPdf(signedPdf);
            String link = infrai.presignDownload();
            return new SignedContract(signature, link);
        } catch (IOException | InterruptedException | RuntimeException failure) {
            // Only roll back resources owned by this successful bucket creation.
            if (storageAttempted) {
                try { infrai.deleteStoredPdf(); }
                catch (Exception cleanup) { failure.addSuppressed(cleanup); }
            }
            try { infrai.deleteBucket(); }
            catch (Exception cleanup) { failure.addSuppressed(cleanup); }
            throw failure;
        }
    }

    public record SignedContract(String signatureResponse, String downloadResponse) {}
}
