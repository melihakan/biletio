import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;

public class JwtKeys {
    public static void main(String[] args) throws Exception {
        Path directory = Path.of("/keys");
        Files.createDirectories(directory);
        Path privateKey = directory.resolve("private.pem");
        Path publicKey = directory.resolve("public.pem");
        if (Files.exists(privateKey) && Files.exists(publicKey)) {
            System.out.println("Existing JWT key pair preserved.");
            return;
        }
        if (Files.exists(privateKey) || Files.exists(publicKey)) {
            throw new IllegalStateException("JWT key pair is incomplete. Restore the matching key before starting.");
        }
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair pair = generator.generateKeyPair();
        Base64.Encoder encoder = Base64.getMimeEncoder(64, new byte[]{'\n'});
        Files.writeString(privateKey, "-----BEGIN PRIVATE KEY-----\n"
                + encoder.encodeToString(pair.getPrivate().getEncoded()) + "\n-----END PRIVATE KEY-----\n",
                StandardCharsets.US_ASCII);
        Files.setPosixFilePermissions(privateKey, PosixFilePermissions.fromString("rw-------"));
        Files.writeString(publicKey, "-----BEGIN PUBLIC KEY-----\n"
                + encoder.encodeToString(pair.getPublic().getEncoded()) + "\n-----END PUBLIC KEY-----\n",
                StandardCharsets.US_ASCII);
        Files.setPosixFilePermissions(publicKey, PosixFilePermissions.fromString("rw-r--r--"));
        System.out.println("JWT key pair created.");
    }
}
