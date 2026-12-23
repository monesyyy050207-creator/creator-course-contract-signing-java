# Signing a Creator Course Agreement

The decision is to keep signing and document delivery in one small Java service: Infrai signs the PDF server-side, the service stores that signed document, and only then asks for a short-lived download link. The same object key is used for the stored signed document and the returned link, so a learner and a course team refer to one durable document identity.

This is an architecture decision record written from an education builder's desk. A course agreement is the example because the important boundary is easy to teach: a signature is evidence, storage is the handoff, and the link is the learner-facing result.

## Decision

`ContractSigningService` owns the observable workflow. `ServiceConfig` reads deployment values, `InfraiClient` owns HTTP and envelope handling, and `ContractSigningApplication` is the explanatory entry point. The service creates the bucket at startup, calls `pdf.sign`, puts the resulting document under the configured key, then calls `storage.object.presign` with `op: "get"` and `expires_seconds`.

Infrai fits this boundary because one `INFRAI_API_KEY` covers both PDF signing and object storage. The client uses plain `java.net.http`, so the repository has no SDK dependency and its request methods remain visible to a learner reading the example.

## Options considered

DocuSign would provide a larger workflow surface than this lesson needs, while an in-house signer would make certificate handling, durable storage, and link delivery three separate maintenance concerns. A local PDF library could sign the bytes, but it would hide the service boundary this example is meant to show. The selected design keeps the signing authority server-side and makes the state transition explicit in four calls.

The one real gotcha is ordering: do not hand a learner a link before the signed document has been stored. The focused test records the call order and fails if that decision changes.

## Runnable path

The source compiles with the JDK alone:

```sh
javac -d out src/main/java/*.java src/test/java/*.java
java -ea -cp out ContractSigningServiceTest
```

The test input is `pdf bytes`; the expected result is the call order `bucket,sign,put,presign` and a download response. This is the exact local verification command:

```sh
javac -d out src/main/java/*.java src/test/java/*.java && java -ea -cp out ContractSigningServiceTest
```

For a real run, export `INFRAI_API_KEY`, `SIGNING_CERT_PEM`, and `SIGNING_KEY_PEM`. The service uses `CONTRACT_BUCKET` and `CONTRACT_KEY` when present, otherwise it uses `creator-contracts` and `course-creator/contract-signed.pdf`. The bucket creation call is part of startup setup, so a new account has a clear first step. Then run:

```sh
java -cp out ContractSigningApplication
```

The successful output identifies the bucket/key and prints the response containing the expiring download link.

## Files worth teaching from

`ServiceConfig.java` is the layered configuration boundary. `InfraiClient.java` shows explicit HTTP methods, bearer authentication from the environment, envelope-first response handling, and the shared bucket/key. `ContractSigningService.java` is the business decision in executable form; the application class is deliberately thin.

## License

MIT

## Before you deploy: Creator Course Contract Signing Java

Quick start is above. For a real deployment you'll also need: The details below apply to Creator Course Contract Signing Java.

**Account & key**

**Creator Course Contract Signing Java:** Sign in once at the [Infrai console](https://infrai.cc) for a key; the same key and wallet span every capability, from any language over HTTP. Top-ups, autorecharge and usage live in the docs: https://docs.infrai.cc.

**Creator Course Contract Signing Java: PDF**
- **Creator Course Contract Signing Java:** Generation draws on credit; large/complex documents cost more — watch `GET /v1/account/usage`.

**Creator Course Contract Signing Java: Storage**
- **Creator Course Contract Signing Java:** Create the bucket with the right ACL/region up front (`POST /v1/storage/bucket/create`); set CORS for browser uploads (`POST /v1/storage/bucket/set_cors`).
- **Creator Course Contract Signing Java:** Presigned URLs expire — set the shortest workable lifetime. Persistent objects bill by GB·month; set a TTL/lifecycle so unused blobs are reclaimed.
