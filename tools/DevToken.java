import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Base64;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * DEV ONLY: prints an HS256 JWT so you can call protected endpoints before
 * identity-service (A) exists. Same claims as the agreed contract: sub, email, roles, exp.
 *
 * Usage (from the repository root, JDK 21, no build needed):
 *   java tools/DevToken.java LIBRARIAN
 *   java tools/DevToken.java STUDENT 42
 *
 * The key is read from the JWT_SECRET environment variable, or from .env.
 */
public class DevToken {

    public static void main(String[] args) throws Exception {
        String role = args.length > 0 ? args[0].toUpperCase() : "STUDENT";
        String userId = args.length > 1 ? args[1] : "1";
        String secret = readSecret();

        long now = Instant.now().getEpochSecond();
        String header = "{\"alg\":\"HS256\",\"typ\":\"JWT\"}";
        String payload = "{\"sub\":\"" + userId + "\",\"email\":\"" + role.toLowerCase() + "@studyspot.dev\","
                + "\"roles\":[\"" + role + "\"],\"iat\":" + now + ",\"exp\":" + (now + 8 * 3600) + "}";

        String unsigned = b64(header.getBytes(StandardCharsets.UTF_8)) + "." + b64(payload.getBytes(StandardCharsets.UTF_8));
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        System.out.println(unsigned + "." + b64(mac.doFinal(unsigned.getBytes(StandardCharsets.UTF_8))));
    }

    private static String readSecret() throws Exception {
        String env = System.getenv("JWT_SECRET");
        if (env != null && !env.isBlank()) {
            return env;
        }
        Path dotEnv = Path.of(".env");
        if (Files.exists(dotEnv)) {
            for (String line : Files.readAllLines(dotEnv)) {
                if (line.startsWith("JWT_SECRET=")) {
                    return line.substring("JWT_SECRET=".length()).trim();
                }
            }
        }
        throw new IllegalStateException("Set JWT_SECRET or create .env (cp .env.example .env)");
    }

    private static String b64(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
