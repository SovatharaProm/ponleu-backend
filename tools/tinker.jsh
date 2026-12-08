import com.ponleu.config.PersonalDataProperties;
import com.ponleu.security.PersonalDataProtector;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HexFormat;

Path envFile = Files.exists(Path.of("backend/.env")) ? Path.of("backend/.env") : Path.of(".env");

String env(String key) {
    String fromEnvironment = System.getenv(key);
    if (fromEnvironment != null && !fromEnvironment.isBlank()) {
        return fromEnvironment;
    }
    try {
        return Files.readAllLines(envFile).stream()
                .filter(line -> line.startsWith(key + "="))
                .map(line -> line.substring(key.length() + 1).trim())
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(key + " is missing from " + envFile.toAbsolutePath()));
    } catch (IOException exception) {
        throw new UncheckedIOException(exception);
    }
}

PersonalDataProtector crypt = new PersonalDataProtector(new PersonalDataProperties(env("PERSONAL_DATA_SECRET")));

byte[] stored(String value) {
    String hex = value.strip();
    if (hex.startsWith("\\x") || hex.startsWith("0x")) {
        hex = hex.substring(2);
    }
    return HexFormat.of().parseHex(hex);
}

String decrypt(String value) {
    return crypt.decryptText(stored(value));
}

String encrypt(String plain) {
    return HexFormat.of().formatHex(crypt.encryptText(plain));
}

String hash(String nationalId) {
    return crypt.nationalIdHash(nationalId);
}

System.out.println("""
        PONLEU tinker, key from %s
          decrypt("cf258f3f...")    hex of an *_encrypted column -> plain text
          encrypt("012345678")      plain text -> hex for an *_encrypted column
          hash("100000000001")      national ID -> national_id_hash, to find rows
        Get the hex with: SELECT encode(full_name_en_encrypted, 'hex') FROM mlvt_returnees WHERE record_id = 'RET001';
        Type /exit to leave.""".formatted(envFile.toAbsolutePath().normalize()));
