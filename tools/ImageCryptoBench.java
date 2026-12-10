import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.security.SecureRandom;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

public class ImageCryptoBench {
    public static void main(String[] args) throws Exception {
        SecureRandom random = new SecureRandom();
        byte[] key = new byte[32];
        random.nextBytes(key);
        SecretKeySpec spec = new SecretKeySpec(key, "AES");
        for (int size : new int[] {5 * 1024 * 1024, 2 * 1024 * 1024, 300 * 1024}) {
            byte[] image = new byte[size];
            random.nextBytes(image);
            for (int warm = 0; warm < 200; warm++) {
                round(spec, image, random);
            }
            int rounds = 200;
            long start = System.nanoTime();
            for (int i = 0; i < rounds; i++) {
                round(spec, image, random);
            }
            double ms = (System.nanoTime() - start) / 1e6 / rounds;
            System.out.printf("%5d KB: encrypt + decrypt + SHA-256 = %.2f ms%n", size / 1024, ms);
        }
    }

    static void round(SecretKeySpec key, byte[] image, SecureRandom random) throws Exception {
        byte[] iv = new byte[12];
        random.nextBytes(iv);
        Cipher encrypt = Cipher.getInstance("AES/GCM/NoPadding");
        encrypt.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(128, iv));
        byte[] sealed = ByteBuffer.allocate(12 + image.length + 16).put(iv).put(encrypt.doFinal(image)).array();
        Cipher decrypt = Cipher.getInstance("AES/GCM/NoPadding");
        decrypt.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, sealed, 0, 12));
        byte[] plain = decrypt.doFinal(sealed, 12, sealed.length - 12);
        MessageDigest.getInstance("SHA-256").digest(plain);
    }
}
