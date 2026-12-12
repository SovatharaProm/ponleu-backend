import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import javax.imageio.ImageIO;

public class GenerateMockData {

    private record Account(String username, String fullName, String role, boolean active, boolean temporaryPassword, List<String> communes) {
    }

    private record Member(String nationalId, String nameKh, String nameEn, String sex, LocalDate dateOfBirth, String relationship,
                          String maritalStatus, String disability) {
    }

    private record Household(String householdId, String commune, String registrationStatus, String registrationUnit, String cardStatus,
                             String cardLevel, LocalDate cardExpiresOn, String assessmentStatus, LocalDate lastAssessedOn, List<Member> members) {
    }

    private record Returnee(String recordId, String transaction, String nationalId, String nameKh, String nameEn, String sex, LocalDate dateOfBirth,
                            String phone, LocalDate returnDate, String returnFrom, String returnReason, String employmentStatus, String commune,
                            String addressLine1, int receivedHoursAgo) {
    }

    private record TaskSeed(String number, String recordId, String householdId, String type, String priority, String status, String holdReason,
                            String outcome, String rule, String matchResult, String differingFields, String reason, String action, String officer,
                            String unassignedReason, String previousTask, String duplicateOf, int createdHoursAgo, Integer finishedHoursAgo) {
    }

    private record StoredImage(String fileName, String contentType, int size, String sha256) {
    }

    private record Activity(String task, String action, String from, String to, String remarks, String username, int hoursAgo) {
    }

    private static final ZoneOffset PHNOM_PENH = ZoneOffset.ofHours(7);
    private static final DateTimeFormatter LONG_DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String MLVT_FIELDS = "recordId,nationalId,fullNameKh,fullNameEn,sex,dateOfBirth,phone,returnDate,returnFrom,returnReason,"
            + "employmentStatus,address.line1,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,updatedAt";
    private static final String IDPOOR_FIELDS = "householdId,registrationStatus,registrationUnit,equityCard.status,equityCard.level,equityCard.expiresOn,"
            + "assessment.status,assessment.lastAssessedOn,address.provinceCode,address.districtCode,address.communeCode,address.villageCode,"
            + "members[].nationalId,members[].fullNameKh,members[].fullNameEn,members[].sex,members[].dateOfBirth,members[].relationshipToHead,"
            + "members[].maritalStatus,members[].disability,members[].vitalStatus,updatedAt";
    private static final Map<String, String> COMMUNE_NAMES = Map.ofEntries(Map.entry("120101", "Tonle Basak"), Map.entry("120110", "Tuol Tumpung Ti Muoy"),
            Map.entry("120208", "Chey Chumneah"), Map.entry("120211", "Voat Phnum"), Map.entry("120306", "Mittapheap"), Map.entry("120307", "Veal Vong"),
            Map.entry("120404", "Tuek L'ak Ti Muoy"), Map.entry("120407", "Boeng Kak Ti Muoy"), Map.entry("120608", "Stueng Mean Chey Ti Muoy"),
            Map.entry("120611", "Boeng Tumpun Ti Muoy"), Map.entry("120801", "Phnom Penh Thmei"), Map.entry("120802", "Tuek Thla"),
            Map.entry("121301", "Boeng Keng Kang Ti Muoy"), Map.entry("121302", "Boeng Keng Kang Ti Pir"));

    private final SecretKeySpec encryptionKey;
    private final SecretKeySpec hashKey;
    private final String passwordHash;
    private final Path imageDirectory;
    private final OffsetDateTime now = OffsetDateTime.now(PHNOM_PENH).truncatedTo(ChronoUnit.MINUTES);
    private final LocalDate today = now.toLocalDate();
    private final Map<String, StoredImage> images = new LinkedHashMap<>();

    private final List<Account> accounts = List.of(
            new Account("admin.demo", "Demo Admin", "ADMIN", true, false, List.of()),
            new Account("officer.1201", "Officer Chamkar Mon", "OFFICER", true, false, List.of("120101", "120110")),
            new Account("officer.1202", "Officer Doun Penh", "OFFICER", true, false, List.of("120208", "120211")),
            new Account("officer.1203", "Officer Prampir Meakkakra", "OFFICER", true, false, List.of("120306", "120307")),
            new Account("officer.1204", "Officer Tuol Kouk", "OFFICER", true, false, List.of("120404", "120407")),
            new Account("officer.1206", "Officer Mean Chey", "OFFICER", true, false, List.of("120608", "120609", "120610", "120611", "120612")),
            new Account("officer.1208", "Officer Saen Sokh", "OFFICER", true, false, List.of("120801", "120802")),
            new Account("officer.1213", "Officer Boeng Keng Kang", "OFFICER", true, false, List.of("121301", "121302")),
            new Account("officer.1208.old", "Former Officer Saen Sokh", "OFFICER", false, false, List.of("120801")),
            new Account("officer.1206.new", "New Officer Mean Chey", "OFFICER", true, true, List.of("120608")));

    private final List<Household> households;
    private final List<Returnee> returnees;
    private final List<TaskSeed> tasks;

    private GenerateMockData(String personalDataSecret, String passwordHash, Path imageDirectory) throws Exception {
        byte[] secret = personalDataSecret.getBytes(StandardCharsets.UTF_8);
        this.encryptionKey = new SecretKeySpec(hmac(secret, "ponleu-personal-data-encryption"), "AES");
        this.hashKey = new SecretKeySpec(hmac(secret, "ponleu-national-id-hash"), "HmacSHA256");
        this.passwordHash = passwordHash;
        this.imageDirectory = imageDirectory;
        this.households = households();
        this.returnees = returnees();
        this.tasks = tasks();
    }

    public static void main(String[] args) throws Exception {
        System.setProperty("java.awt.headless", "true");
        if (args.length != 2) {
            System.err.println("Usage: java backend/tools/GenerateMockData.java backend/.env storage/mock_data.sql");
            System.exit(2);
        }
        Path envFile = Path.of(args[0]).toAbsolutePath();
        Map<String, String> env = readEnv(envFile);
        Path storage = Path.of(env.getOrDefault("STORAGE_PATH", "storage"));
        Path imageDirectory = (storage.isAbsolute() ? storage : envFile.getParent().resolve(storage)).resolve("images").normalize();
        GenerateMockData generator = new GenerateMockData(required(env, "PERSONAL_DATA_SECRET"), bcrypt(required(env, "DEMO_OFFICER_PASSWORD"), envFile.getParent()),
                imageDirectory);
        generator.writeImages();
        Path output = Path.of(args[1]);
        if (output.toAbsolutePath().getParent() != null) {
            Files.createDirectories(output.toAbsolutePath().getParent());
        }
        Files.writeString(output, generator.sql());
        System.out.println("1. Wrote " + generator.images.size() + " encrypted mock images to " + imageDirectory);
        System.out.println("2. Wrote " + output + ". Run it on a database without case data (reset it, start the backend once, then run the file).");
        System.out.println("   Every mock account logs in with DEMO_OFFICER_PASSWORD; officer.1206.new must change it at the first login.");
    }

    private List<Household> households() {
        return List.of(
                new Household("HH-120802-0001", "120802", "REGISTERED", "HOUSEHOLD", "ACTIVE", "POOR_1", today.plusDays(300), "COMPLETED",
                        today.minusDays(420), List.of(
                        new Member("110000000101", "សុខ តារា", "Sok Dara", "M", LocalDate.of(1990, 4, 12), "HEAD", "MARRIED", "NONE"),
                        new Member("110000000102", "ម៉ៅ សុភា", "Mao Sophea", "F", LocalDate.of(1992, 8, 3), "SPOUSE", "MARRIED", "NONE"),
                        new Member(null, "សុខ ពិសិដ្ឋ", "Sok Piseth", "M", LocalDate.of(2015, 1, 20), "CHILD", "SINGLE", "NONE"),
                        new Member(null, "សុខ ស្រីលក្ខ", "Sok Sreyleak", "F", LocalDate.of(2018, 6, 9), "CHILD", "SINGLE", "NONE"))),
                new Household("HH-120802-0002", "120802", "NOT_REGISTERED", "HOUSEHOLD", null, null, null, "NOT_ASSESSED", null, List.of(
                        new Member("110000000201", "ចាន់ ធីតា", "Chan Thida", "F", LocalDate.of(1968, 2, 14), "HEAD", "WIDOWED", "NONE"),
                        new Member("110000000202", "ចាន់ ស្រីនាង", "Chan Sreyneang", "F", LocalDate.of(1996, 11, 30), "CHILD", "SINGLE", "NONE"),
                        new Member(null, "ចាន់ វណ្ណា", "Chan Vanna", "M", LocalDate.of(2001, 5, 5), "CHILD", "SINGLE", "SEVERE"))),
                new Household("HH-120608-0001", "120608", "REGISTERED", "HOUSEHOLD", "EXPIRED", "POOR_2", today.minusDays(60), "COMPLETED",
                        today.minusDays(800), List.of(
                        new Member("110000000301", "មាស ឫទ្ធិ", "Meas Rith", "M", LocalDate.of(1985, 9, 1), "HEAD", "MARRIED", "NONE"),
                        new Member(null, "សេង សុខា", "Seng Sokha", "F", LocalDate.of(1987, 3, 22), "SPOUSE", "MARRIED", "MODERATE"))),
                new Household("HH-121302-0001", "121302", "REGISTERED", "HOUSEHOLD", "ACTIVE", "AT_RISK", today.plusDays(500), "IN_PROGRESS",
                        today.minusDays(30), List.of(
                        new Member("110000001001", "អ៊ុក ប៊ុនធឿន", "Ouk Bunthoeun", "M", LocalDate.of(1983, 12, 2), "HEAD", "MARRIED", "NONE"),
                        new Member(null, "ហ៊ុល ស្រីមុំ", "Hul Sreymom", "F", LocalDate.of(1986, 7, 17), "SPOUSE", "MARRIED", "NONE"))),
                new Household("HH-120801-0001", "120801", "REGISTERED", "HOUSEHOLD", "ACTIVE", "POOR_2", today.plusDays(120), "COMPLETED",
                        today.minusDays(700), List.of(
                        new Member("110000000601", "ញឹម សុខា", "Nhem Sokha", "F", LocalDate.of(1979, 10, 10), "HEAD", "DIVORCED", "NONE"),
                        new Member(null, "ញឹម រតនា", "Nhem Rathana", "F", LocalDate.of(2004, 4, 4), "CHILD", "SINGLE", "NONE"),
                        new Member(null, "ញឹម សំណាង", "Nhem Samnang", "M", LocalDate.of(2009, 9, 19), "CHILD", "SINGLE", "NONE"))),
                new Household("HH-120307-0001", "120307", "NOT_REGISTERED", "HOUSEHOLD", null, null, null, "NOT_ASSESSED", null, List.of(
                        new Member("110000000801", "សំ វុទ្ធី", "Sam Vuthy", "M", LocalDate.of(1994, 1, 8), "HEAD", "MARRIED", "NONE"),
                        new Member(null, "លី ចន្ធូ", "Ly Chanthou", "F", LocalDate.of(1995, 2, 25), "SPOUSE", "MARRIED", "NONE"))));
    }

    private List<Returnee> returnees() {
        String first = "MOCK-MLVT-0001";
        String second = "MOCK-MLVT-0002";
        return List.of(
                new Returnee("MOCK-RET-001", first, "110000000101", "សុខ តារា", "Sok Dara", "M", LocalDate.of(1990, 4, 12), "012100101",
                        today.minusDays(9), "TH", "BORDER_CONFLICT", "UNEMPLOYED", "120802", "Near Wat Banteay Neang", 200),
                new Returnee("MOCK-RET-002", first, "110000000202", "ចាន់ ស្រីនាង", "Chan Sreyneang", "F", LocalDate.of(1996, 11, 30), "012100102",
                        today.minusDays(9), "TH", "JOB_LOSS", "UNEMPLOYED", "120802", "Beside the market", 200),
                new Returnee("MOCK-RET-003", first, "110000000303", "កែវ ពិសី", "Keo Pisey", "F", LocalDate.of(1993, 7, 7), "012100103",
                        today.minusDays(10), "MY", "CONTRACT_ENDED", "UNEMPLOYED", "120802", "Behind the primary school", 200),
                new Returnee("MOCK-RET-004", first, "110000000301", "មាស ឫទ្ធី", "Meas Rithy", "M", LocalDate.of(1985, 9, 1), "012100104",
                        today.minusDays(11), "TH", "BORDER_CONFLICT", "UNEMPLOYED", "120608", "Village road 3", 200),
                new Returnee("MOCK-RET-005", first, "110000000505", "ហេង សុផល", "Heng Sophal", "M", LocalDate.of(1988, 3, 15), "012100105",
                        today.minusDays(40), "KR", "DEPORTED", "UNEMPLOYED", "120611", "Near the health centre", 900),
                new Returnee("MOCK-RET-006", first, "110000000601", "ញឹម សុខា", "Nhem Sokha", "F", LocalDate.of(1979, 10, 10), "012100106",
                        today.minusDays(12), "TH", "FAMILY_REASONS", "UNEMPLOYED", "120801", "East of the bridge", 200),
                new Returnee("MOCK-RET-007", first, null, "ពៅ ចិន្តា", "Pov Chenda", "F", LocalDate.of(1999, 12, 24), "012100107",
                        today.minusDays(8), "MY", "JOB_LOSS", null, "120801", "Next to the rice mill", 200),
                new Returnee("MOCK-RET-008", first, "110000000801", "សំ វុទ្ធី", "Sam Vuthy", "M", LocalDate.of(1994, 1, 8), "012100108",
                        today.minusDays(13), "TH", "BORDER_CONFLICT", "UNEMPLOYED", "120307", "Opposite the pagoda", 200),
                new Returnee("MOCK-RET-009", first, "110000000909", "គឹម ស្រីពៅ", "Kim Sreypov", "F", LocalDate.of(1997, 5, 18), "012100109",
                        today.minusDays(7), "TH", "JOB_LOSS", "UNEMPLOYED", "120101", "Riverside house 12", 200),
                new Returnee("MOCK-RET-010", first, "110000001001", "អ៊ុក ប៊ុនធឿន", "Ouk Bunthoeun", "M", LocalDate.of(1983, 12, 2), "012100110",
                        today.minusDays(14), "TH", "CONTRACT_ENDED", "UNEMPLOYED", "121302", "Near the commune office", 200),
                new Returnee("MOCK-RET-011", first, "110000001111", "លឹម ចន្ថា", "Lim Chantha", "M", LocalDate.of(1991, 6, 6), "012100111",
                        today.minusDays(14), "TH", "OTHER", "EMPLOYED", "121302", "Main road", 200),
                new Returnee("MOCK-RET-012", first, "110000001212", "ផាន់ សុភា", "Phan Sophea", "F", LocalDate.of(1995, 3, 3), "012100112",
                        today.minusDays(6), "MY", "JOB_LOSS", "UNEMPLOYED", null, null, 200),
                new Returnee("MOCK-RET-013", second, "110000000505", "ហេង សុផល", "Heng Sophal", "M", LocalDate.of(1988, 3, 15), "097100113",
                        today.minusDays(3), "TH", "JOB_LOSS", "UNEMPLOYED", "120611", "Near the health centre", 60),
                new Returnee("MOCK-RET-014", second, "110000000101", "សុខ តារា", "Sok Dara", "M", LocalDate.of(1990, 4, 12), "097100114",
                        today.minusDays(9), "TH", "BORDER_CONFLICT", "UNEMPLOYED", "120802", "Near Wat Banteay Neang", 60),
                new Returnee("MOCK-RET-015", second, "110000001515", "ម៉ៅ រចនា", "Mao Rachana", "F", LocalDate.of(1998, 8, 8), "097100115",
                        today.minusDays(20), "TH", "JOB_LOSS", "UNEMPLOYED", "120801", "Near the bus stop", 400),
                new Returnee("MOCK-RET-016", second, "110000001616", "ទេព សុវណ្ណ", "Tep Sovann", "M", LocalDate.of(1992, 2, 2), "097100116",
                        today.minusDays(2), "TH", "BORDER_CONFLICT", "UNEMPLOYED", "120608", "House 4, village 1", 60));
    }

    private List<TaskSeed> tasks() {
        return List.of(
                new TaskSeed("TSK-00000001", "MOCK-RET-001", "HH-120802-0001", "REASSESSMENT", "MEDIUM", "PENDING", null, null, "INCOME_LOST", "MATCHED",
                        null, returned("MOCK-RET-001") + " Household HH-120802-0001 holds an active POOR_1 equity card, but its income has changed.",
                        "Visit the household and update its details for IDPoor.", "officer.1208", null, null, null, 199, null),
                new TaskSeed("TSK-00000002", "MOCK-RET-002", "HH-120802-0002", "REASSESSMENT", "URGENT", "PENDING", null, null, "INCOME_LOST", "MATCHED",
                        null, returned("MOCK-RET-002") + " Household HH-120802-0002 is in IDPoor's data but not registered. Priority raised: "
                        + "female-headed household, member with a disability.", "Visit the household and update its details for IDPoor.",
                        "officer.1208", null, null, null, 199, null),
                new TaskSeed("TSK-00000003", "MOCK-RET-003", null, "INITIAL_ASSESSMENT", "HIGH", "IN_PROGRESS", null, null, "INCOME_LOST", "NO_IDPOOR_DATA",
                        null, returned("MOCK-RET-003") + " No IDPoor data received for this person.", "Visit the household and fill in its details for IDPoor.",
                        "officer.1208", null, null, null, 199, null),
                new TaskSeed("TSK-00000004", "MOCK-RET-004", "HH-120608-0001", "REASSESSMENT", "HIGH", "ON_HOLD", "CANNOT_CONTACT", null, "INCOME_LOST",
                        "DETAILS_DIFFER", "fullNameEn", returned("MOCK-RET-004") + " Household HH-120608-0001's equity card expired on "
                        + LONG_DATE.format(today.minusDays(60)) + ". Details differ from IDPoor: fullNameEn.",
                        "Visit the household and update its details for IDPoor.", "officer.1206", null, null, null, 199, null),
                new TaskSeed("TSK-00000005", "MOCK-RET-005", null, "INITIAL_ASSESSMENT", "HIGH", "COMPLETED", null, "NOT_FOUND", "INCOME_LOST", "NO_IDPOOR_DATA",
                        null, returned("MOCK-RET-005") + " No IDPoor data received for this person.", "Visit the household and fill in its details for IDPoor.",
                        "officer.1206", null, null, null, 899, 700),
                new TaskSeed("TSK-00000006", "MOCK-RET-006", "HH-120801-0001", "REASSESSMENT", "HIGH", "COMPLETED", null, "VISITED", "INCOME_LOST", "MATCHED",
                        null, returned("MOCK-RET-006") + " Household HH-120801-0001 holds an active POOR_2 equity card, but its income has changed.",
                        "Visit the household and update its details for IDPoor.", "officer.1208", null, null, null, 199, 30),
                new TaskSeed("TSK-00000007", "MOCK-RET-007", null, "DATA_VERIFICATION", "MEDIUM", "PENDING", null, null, "IDENTITY_UNKNOWN", "NOT_CHECKED",
                        null, returned("MOCK-RET-007") + " MLVT sent no national ID, so the household could not be checked in IDPoor.",
                        "Check the person's national ID card during the visit and record the number.", null, "MISSING_NATIONAL_ID", null, null, 199, null),
                new TaskSeed("TSK-00000008", "MOCK-RET-008", "HH-120307-0001", "REASSESSMENT", "HIGH", "COMPLETED", null, "VISITED", "INCOME_LOST", "MATCHED",
                        null, returned("MOCK-RET-008") + " Household HH-120307-0001 is in IDPoor's data but not registered.",
                        "Visit the household and update its details for IDPoor.", "officer.1203", null, null, null, 199, 20),
                new TaskSeed("TSK-00000009", "MOCK-RET-009", null, "INITIAL_ASSESSMENT", "HIGH", "PENDING", null, null, "INCOME_LOST", "NO_IDPOOR_DATA",
                        null, returned("MOCK-RET-009") + " No IDPoor data received for this person.", "Visit the household and fill in its details for IDPoor.",
                        null, "NO_OFFICER_FOR_COMMUNE", null, null, 199, null),
                new TaskSeed("TSK-00000010", "MOCK-RET-012", null, "INITIAL_ASSESSMENT", "HIGH", "PENDING", null, null, "INCOME_LOST", "NO_IDPOOR_DATA",
                        null, returned("MOCK-RET-012") + " No IDPoor data received for this person.", "Visit the household and fill in its details for IDPoor.",
                        null, "MISSING_LOCATION", null, null, 199, null),
                new TaskSeed("TSK-00000011", "MOCK-RET-015", null, "INITIAL_ASSESSMENT", "HIGH", "COMPLETED", null, "DUPLICATE", "INCOME_LOST", "NO_IDPOOR_DATA",
                        null, returned("MOCK-RET-015") + " No IDPoor data received for this person.", "Visit the household and fill in its details for IDPoor.",
                        "officer.1208.old", null, null, "TSK-00000006", 399, 300),
                new TaskSeed("TSK-00000012", "MOCK-RET-013", null, "INITIAL_ASSESSMENT", "HIGH", "PENDING", null, null, "INCOME_LOST", "NO_IDPOOR_DATA",
                        null, returned("MOCK-RET-013") + " No IDPoor data received for this person.", "Visit the household and fill in its details for IDPoor.",
                        "officer.1206", null, "TSK-00000005", null, 59, null));
    }

    private String returned(String recordId) {
        Returnee returnee = returnee(recordId);
        String reason = switch (returnee.returnReason()) {
            case "JOB_LOSS" -> "job loss";
            case "CONTRACT_ENDED" -> "end of contract";
            case "BORDER_CONFLICT" -> "border conflict";
            case "DEPORTED" -> "deportation";
            case "FAMILY_REASONS" -> "family reasons";
            default -> "other reasons";
        };
        String employment = returnee.employmentStatus() == null ? "MLVT has no employment status" : "Unemployed";
        return "Returned " + LONG_DATE.format(returnee.returnDate()) + " from " + returnee.returnFrom() + " after " + reason + ". " + employment + ".";
    }

    private Returnee returnee(String recordId) {
        return returnees.stream().filter(candidate -> candidate.recordId().equals(recordId)).findFirst().orElseThrow();
    }

    private Household household(String householdId) {
        return households.stream().filter(candidate -> candidate.householdId().equals(householdId)).findFirst().orElseThrow();
    }

    private void writeImages() throws Exception {
        Files.createDirectories(imageDirectory);
        for (String recordId : List.of("MOCK-RET-001", "MOCK-RET-003", "MOCK-RET-006", "MOCK-RET-008")) {
            Returnee returnee = returnee(recordId);
            store(recordId + ":PHOTO", portrait(returnee));
            store(recordId + ":NATIONAL_ID_FRONT", idFront(returnee));
            if (!recordId.equals("MOCK-RET-003")) {
                store(recordId + ":NATIONAL_ID_BACK", idBack(returnee));
            }
        }
        store("TSK-00000006:VISIT", visitPhoto("TSK-00000006", "120801"));
        store("TSK-00000008:VISIT", visitPhoto("TSK-00000008", "120307"));
    }

    private void store(String key, byte[] png) throws Exception {
        String fileName = UUID.randomUUID() + ".bin";
        Files.write(imageDirectory.resolve(fileName), encrypt(png));
        images.put(key, new StoredImage(fileName, "image/png", png.length, sha256(png)));
    }

    private static byte[] portrait(Returnee returnee) throws Exception {
        BufferedImage image = new BufferedImage(300, 400, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = canvas(image, new Color(0xE8EEF4));
        g.setColor(new Color(0x7A8CA3));
        g.fillOval(95, 70, 110, 130);
        g.fillRoundRect(55, 210, 190, 190, 90, 90);
        label(g, "MOCK PHOTO", 20, 30, 18, Color.DARK_GRAY);
        label(g, returnee.nameEn(), 20, 385, 16, Color.WHITE);
        return png(image, g);
    }

    private static byte[] idFront(Returnee returnee) throws Exception {
        BufferedImage image = new BufferedImage(640, 400, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = canvas(image, new Color(0xDCEFE3));
        g.setColor(new Color(0x1F6B45));
        g.fillRect(0, 0, 640, 60);
        label(g, "KINGDOM OF CAMBODIA - NATIONAL ID CARD (MOCK)", 20, 38, 20, Color.WHITE);
        g.setColor(new Color(0x9FB3C8));
        g.fillRect(30, 90, 150, 190);
        label(g, "Name: " + returnee.nameEn(), 210, 120, 20, Color.BLACK);
        label(g, "ID: " + (returnee.nationalId() == null ? "-" : returnee.nationalId()), 210, 160, 20, Color.BLACK);
        label(g, "Sex: " + returnee.sex(), 210, 200, 20, Color.BLACK);
        label(g, "Born: " + returnee.dateOfBirth(), 210, 240, 20, Color.BLACK);
        label(g, "NOT A REAL DOCUMENT", 210, 340, 18, new Color(0xB3261E));
        return png(image, g);
    }

    private static byte[] idBack(Returnee returnee) throws Exception {
        BufferedImage image = new BufferedImage(640, 400, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = canvas(image, new Color(0xF1F1EC));
        g.setColor(Color.BLACK);
        for (int x = 40; x < 600; x += 7) {
            g.fillRect(x, 300, (x / 7) % 3 + 1, 60);
        }
        label(g, "Address: " + (returnee.addressLine1() == null ? "-" : returnee.addressLine1()), 40, 120, 20, Color.BLACK);
        label(g, "Commune: " + (returnee.commune() == null ? "-" : returnee.commune()), 40, 160, 20, Color.BLACK);
        label(g, "MOCK - NOT A REAL DOCUMENT", 40, 240, 18, new Color(0xB3261E));
        return png(image, g);
    }

    private static byte[] visitPhoto(String taskNumber, String commune) throws Exception {
        BufferedImage image = new BufferedImage(800, 600, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = canvas(image, new Color(0xBFE3F5));
        g.setColor(new Color(0x7DB46C));
        g.fillRect(0, 400, 800, 200);
        g.setColor(new Color(0xA0522D));
        g.fillRect(280, 260, 240, 180);
        g.setColor(new Color(0x8B3A1E));
        g.fillPolygon(new int[] {260, 400, 540}, new int[] {260, 160, 260}, 3);
        g.setColor(new Color(0x5C3A1E));
        g.fillRect(380, 350, 45, 90);
        label(g, "Visit photo (mock) " + taskNumber, 20, 40, 24, Color.BLACK);
        label(g, COMMUNE_NAMES.getOrDefault(commune, commune), 20, 75, 20, Color.DARK_GRAY);
        return png(image, g);
    }

    private static Graphics2D canvas(BufferedImage image, Color background) {
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(background);
        g.fillRect(0, 0, image.getWidth(), image.getHeight());
        g.setStroke(new BasicStroke(2));
        return g;
    }

    private static void label(Graphics2D g, String text, int x, int y, int size, Color color) {
        g.setColor(color);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, size));
        g.drawString(text, x, y);
    }

    private static byte[] png(BufferedImage image, Graphics2D g) throws Exception {
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    private String sql() throws Exception {
        StringBuilder out = new StringBuilder("BEGIN;\n\n");
        out.append("""
                DO $$
                BEGIN
                    IF NOT EXISTS (SELECT 1 FROM users WHERE role = 'SUPER_ADMIN') THEN
                        RAISE EXCEPTION 'No super admin yet: start the backend once so it creates one, then run this file.';
                    END IF;
                    IF EXISTS (SELECT 1 FROM tasks) OR EXISTS (SELECT 1 FROM mlvt_returnees) OR EXISTS (SELECT 1 FROM idpoor_households) THEN
                        RAISE EXCEPTION 'This database already has case data. Reset it, start the backend once, then run this file.';
                    END IF;
                END $$;

                CREATE TEMPORARY TABLE mock_admin ON COMMIT DROP AS
                SELECT id FROM users WHERE role = 'SUPER_ADMIN' ORDER BY id LIMIT 1;

                """);
        users(out);
        transactions(out);
        idpoor(out);
        mlvt(out);
        imagesAndDocuments(out);
        taskRows(out);
        visits(out);
        submissions(out);
        exchangeLogs(out);
        jobs(out);
        out.append("""
                SELECT setval('task_number_seq', %d);

                COMMIT;

                SELECT 'users' AS table_name, count(*) AS rows FROM users
                UNION ALL SELECT 'officer_communes', count(*) FROM officer_communes
                UNION ALL SELECT 'camdx_transactions', count(*) FROM camdx_transactions
                UNION ALL SELECT 'idpoor_households', count(*) FROM idpoor_households
                UNION ALL SELECT 'idpoor_household_members', count(*) FROM idpoor_household_members
                UNION ALL SELECT 'mlvt_returnees', count(*) FROM mlvt_returnees
                UNION ALL SELECT 'images', count(*) FROM images
                UNION ALL SELECT 'person_documents', count(*) FROM person_documents
                UNION ALL SELECT 'tasks', count(*) FROM tasks
                UNION ALL SELECT 'task_returnees', count(*) FROM task_returnees
                UNION ALL SELECT 'task_activities', count(*) FROM task_activities
                UNION ALL SELECT 'task_visits', count(*) FROM task_visits
                UNION ALL SELECT 'submissions', count(*) FROM submissions
                UNION ALL SELECT 'exchange_logs', count(*) FROM exchange_logs
                UNION ALL SELECT 'processing_jobs', count(*) FROM processing_jobs;
                """.formatted(tasks.size()));
        return out.toString();
    }

    private void users(StringBuilder out) {
        List<String> rows = accounts.stream().map(account -> row(literal(account.username()), literal(account.fullName()),
                literal(account.username() + "@example.com"), literal(account.role()), String.valueOf(account.active()),
                String.valueOf(account.temporaryPassword()), timestamp(now.minusDays(20)),
                account.active() ? "NULL::timestamptz" : timestamp(now.minusDays(3)),
                literal(account.active() ? null : "Handed over to Officer Saen Sokh"))).toList();
        out.append("INSERT INTO users (username, password_hash, has_temporary_password, full_name, email, role, is_active, created_by_id, created_at, ")
                .append("suspended_at, suspended_by_id, suspension_reason)\n")
                .append("SELECT v.username, ").append(literal(passwordHash)).append(", v.temporary_password, v.full_name, v.email, v.role, v.active, ")
                .append("mock_admin.id, v.created_at, v.suspended_at, CASE WHEN v.suspended_at IS NULL THEN NULL ELSE mock_admin.id END, v.suspension_reason")
                .append("\nFROM (VALUES\n").append(rows(rows))
                .append(") AS v (username, full_name, email, role, active, temporary_password, created_at, suspended_at, suspension_reason)\n")
                .append("CROSS JOIN mock_admin\nON CONFLICT (username) DO NOTHING;\n\n");
        List<String> communes = new ArrayList<>();
        for (Account account : accounts) {
            account.communes().forEach(commune -> communes.add(row(literal(account.username()), literal(commune), timestamp(now.minusDays(20)),
                    account.active() ? "NULL::timestamptz" : timestamp(now.minusDays(3)))));
        }
        out.append("INSERT INTO officer_communes (officer_id, commune_code, assigned_by_id, assigned_at, revoked_at, revoked_by_id)\n")
                .append("SELECT u.id, v.commune_code, mock_admin.id, v.assigned_at, v.revoked_at, CASE WHEN v.revoked_at IS NULL THEN NULL ELSE mock_admin.id END")
                .append("\nFROM (VALUES\n").append(rows(communes))
                .append(") AS v (username, commune_code, assigned_at, revoked_at)\nJOIN users u ON u.username = v.username\nCROSS JOIN mock_admin\n")
                .append("ON CONFLICT (officer_id, commune_code) DO NOTHING;\n\n");
    }

    private void transactions(StringBuilder out) {
        out.append("INSERT INTO camdx_transactions (id, data_source_id, received_count, accepted_count, duplicate_count, rejected_count, received_at)\n")
                .append("SELECT v.id, ds.id, v.received, v.accepted, v.duplicates, v.rejected, v.received_at\nFROM (VALUES\n")
                .append(rows(List.of(
                        row(literal("MOCK-IDPOOR-0001"), literal("IDPOOR"), String.valueOf(households.size()), String.valueOf(households.size()), "0", "0",
                                timestamp(now.minusHours(210))),
                        row(literal("MOCK-MLVT-0001"), literal("MLVT"), "13", "12", "0", "1", timestamp(now.minusHours(200))),
                        row(literal("MOCK-MLVT-0002"), literal("MLVT"), "5", "4", "1", "0", timestamp(now.minusHours(60))))))
                .append(") AS v (id, source, received, accepted, duplicates, rejected, received_at)\nJOIN data_sources ds ON ds.code = v.source;\n\n");
    }

    private void idpoor(StringBuilder out) throws Exception {
        List<String> rows = new ArrayList<>();
        for (Household household : households) {
            String commune = household.commune();
            rows.add(row(literal(household.householdId()), literal("MOCK-IDPOOR-0001"), literal(household.registrationStatus()),
                    literal(household.registrationUnit()), literal(household.cardStatus()), literal(household.cardLevel()), date(household.cardExpiresOn()),
                    literal(household.assessmentStatus()), date(household.lastAssessedOn()), literal(commune.substring(0, 2)),
                    literal(commune.substring(0, 4)), literal(commune), literal(commune + "01"), literal(commune),
                    literal("mock-" + household.householdId()), timestamp(now.minusHours(210))));
        }
        out.append("INSERT INTO idpoor_households (household_id, camdx_transaction_id, registration_status, registration_unit, card_status, card_level, "
                        + "card_expires_on, assessment_status, last_assessed_on, reported_province_code, reported_district_code, reported_commune_code, "
                        + "reported_village_code, commune_code, content_hash, source_updated_at, created_at, updated_at)\n")
                .append("SELECT v.*, v.source_updated_at, v.source_updated_at\nFROM (VALUES\n").append(rows(rows))
                .append(") AS v (household_id, camdx_transaction_id, registration_status, registration_unit, card_status, card_level, card_expires_on, "
                        + "assessment_status, last_assessed_on, reported_province_code, reported_district_code, reported_commune_code, "
                        + "reported_village_code, commune_code, content_hash, source_updated_at);\n\n");
        List<String> members = new ArrayList<>();
        for (Household household : households) {
            int position = 1;
            for (Member member : household.members()) {
                members.add(row(literal(household.householdId()), String.valueOf(position++), nationalIdHash(member.nationalId()),
                        encrypted(member.nationalId()), encrypted(member.nameKh()), encrypted(member.nameEn()), literal(member.sex()),
                        encrypted(member.dateOfBirth() == null ? null : member.dateOfBirth().toString()), literal(member.relationship()),
                        literal(member.maritalStatus()), literal(member.disability()), literal("ALIVE")));
            }
        }
        out.append("INSERT INTO idpoor_household_members (idpoor_household_id, position, national_id_hash, national_id_encrypted, full_name_kh_encrypted, "
                        + "full_name_en_encrypted, sex, date_of_birth_encrypted, relationship_to_head, marital_status, disability, vital_status)\n")
                .append("SELECT h.id, v.position, v.national_id_hash, v.national_id_encrypted, v.full_name_kh_encrypted, v.full_name_en_encrypted, v.sex, "
                        + "v.date_of_birth_encrypted, v.relationship_to_head, v.marital_status, v.disability, v.vital_status\nFROM (VALUES\n")
                .append(rows(members))
                .append(") AS v (household_id, position, national_id_hash, national_id_encrypted, full_name_kh_encrypted, full_name_en_encrypted, sex, "
                        + "date_of_birth_encrypted, relationship_to_head, marital_status, disability, vital_status)\n")
                .append("JOIN idpoor_households h ON h.household_id = v.household_id;\n\n");
    }

    private void mlvt(StringBuilder out) throws Exception {
        List<String> rows = new ArrayList<>();
        for (Returnee returnee : returnees) {
            String commune = returnee.commune();
            OffsetDateTime received = now.minusHours(returnee.receivedHoursAgo());
            rows.add(row(literal(returnee.recordId()), literal(returnee.transaction()), nationalIdHash(returnee.nationalId()),
                    encrypted(returnee.nationalId()), encrypted(returnee.nameKh()), encrypted(returnee.nameEn()), literal(returnee.sex()),
                    encrypted(returnee.dateOfBirth().toString()), encrypted(returnee.phone()), date(returnee.returnDate()), literal(returnee.returnFrom()),
                    literal(returnee.returnReason()), literal(returnee.employmentStatus()), literal(commune == null ? null : commune.substring(0, 2)),
                    literal(commune == null ? null : commune.substring(0, 4)), literal(commune), literal(commune == null ? null : commune + "01"),
                    encrypted(returnee.addressLine1()), literal(commune), literal("mock-" + returnee.recordId()), timestamp(received)));
        }
        out.append("INSERT INTO mlvt_returnees (record_id, camdx_transaction_id, national_id_hash, national_id_encrypted, full_name_kh_encrypted, "
                        + "full_name_en_encrypted, sex, date_of_birth_encrypted, phone_encrypted, return_date, return_from, return_reason, employment_status, "
                        + "reported_province_code, reported_district_code, reported_commune_code, reported_village_code, address_line1_encrypted, commune_code, "
                        + "village_id, content_hash, source_updated_at, created_at, updated_at)\n")
                .append("SELECT v.record_id, v.camdx_transaction_id, v.national_id_hash, v.national_id_encrypted, v.full_name_kh_encrypted, "
                        + "v.full_name_en_encrypted, v.sex, v.date_of_birth_encrypted, v.phone_encrypted, v.return_date, v.return_from, v.return_reason, "
                        + "v.employment_status, v.reported_province_code, v.reported_district_code, v.reported_commune_code, v.reported_village_code, "
                        + "v.address_line1_encrypted, v.commune_code, (SELECT vl.id FROM villages vl WHERE vl.commune_code = v.commune_code "
                        + "AND vl.code = v.reported_village_code ORDER BY vl.id LIMIT 1), v.content_hash, v.received_at, v.received_at, v.received_at\n")
                .append("FROM (VALUES\n").append(rows(rows))
                .append(") AS v (record_id, camdx_transaction_id, national_id_hash, national_id_encrypted, full_name_kh_encrypted, full_name_en_encrypted, "
                        + "sex, date_of_birth_encrypted, phone_encrypted, return_date, return_from, return_reason, employment_status, reported_province_code, "
                        + "reported_district_code, reported_commune_code, reported_village_code, address_line1_encrypted, commune_code, content_hash, "
                        + "received_at);\n\n");
    }

    private void imagesAndDocuments(StringBuilder out) {
        List<String> rows = images.values().stream().map(image -> row(literal(image.fileName()), literal(image.contentType()),
                String.valueOf(image.size()), literal(image.sha256()), timestamp(now.minusHours(200)))).toList();
        out.append("INSERT INTO images (file_name, content_type, size_bytes, sha256, created_at)\nVALUES\n").append(rows(rows)).append(";\n\n");
        List<String> documents = new ArrayList<>();
        images.forEach((key, image) -> {
            String[] parts = key.split(":");
            if (parts[0].startsWith("MOCK-RET-")) {
                OffsetDateTime received = now.minusHours(returnee(parts[0]).receivedHoursAgo());
                documents.add(row(literal(parts[0]), literal(parts[1]), literal(image.fileName()), timestamp(received)));
            }
        });
        out.append("INSERT INTO person_documents (mlvt_returnee_id, document_type, image_id, received_at, delete_after)\n")
                .append("SELECT r.id, v.document_type, i.id, v.received_at, v.received_at + interval '90 days'\nFROM (VALUES\n").append(rows(documents))
                .append(") AS v (record_id, document_type, file_name, received_at)\nJOIN mlvt_returnees r ON r.record_id = v.record_id\n")
                .append("JOIN images i ON i.file_name = v.file_name;\n\n");
    }

    private void taskRows(StringBuilder out) {
        for (TaskSeed task : tasks) {
            OffsetDateTime created = now.minusHours(task.createdHoursAgo());
            OffsetDateTime updated = task.finishedHoursAgo() != null ? now.minusHours(task.finishedHoursAgo()) : created.plusHours(1);
            out.append("INSERT INTO tasks (task_number, task_type, priority, status, hold_reason, outcome, rule_code, rule_version, reason, ")
                    .append("recommended_action, match_result, differing_fields, representative_returnee_id, idpoor_household_id, commune_code, village_id, ")
                    .append("assigned_officer_id, unassigned_reason, previous_task_id, duplicate_of_task_id, created_at, updated_at, finished_at)\n")
                    .append("SELECT ").append(String.join(", ", literal(task.number()), literal(task.type()), literal(task.priority()),
                            literal(task.status()), literal(task.holdReason()), literal(task.outcome()), literal(task.rule()), "2", literal(task.reason()),
                            literal(task.action()), literal(task.matchResult()), literal(task.differingFields()), "r.id", "h.id", "r.commune_code",
                            "r.village_id", "oc.officer_id", literal(task.unassignedReason()), "previous.id", "duplicate.id", timestamp(created),
                            timestamp(updated), task.finishedHoursAgo() == null ? "NULL::timestamptz" : timestamp(now.minusHours(task.finishedHoursAgo()))))
                    .append("\nFROM mlvt_returnees r\n")
                    .append("LEFT JOIN idpoor_households h ON h.household_id = ").append(literal(task.householdId())).append("\n")
                    .append("LEFT JOIN users u ON u.username = ").append(literal(task.officer())).append("\n")
                    .append("LEFT JOIN officer_communes oc ON oc.officer_id = u.id AND oc.commune_code = r.commune_code\n")
                    .append("LEFT JOIN tasks previous ON previous.task_number = ").append(literal(task.previousTask())).append("\n")
                    .append("LEFT JOIN tasks duplicate ON duplicate.task_number = ").append(literal(task.duplicateOf())).append("\n")
                    .append("WHERE r.record_id = ").append(literal(task.recordId())).append(";\n\n");
        }
        List<String> links = new ArrayList<>();
        for (TaskSeed task : tasks) {
            links.add(row(literal(task.number()), literal(task.recordId()), timestamp(now.minusHours(task.createdHoursAgo()))));
        }
        links.add(row(literal("TSK-00000001"), literal("MOCK-RET-014"), timestamp(now.minusHours(59))));
        out.append("INSERT INTO task_returnees (task_id, mlvt_returnee_id, linked_at)\nSELECT t.id, r.id, v.linked_at\nFROM (VALUES\n").append(rows(links))
                .append(") AS v (task_number, record_id, linked_at)\nJOIN tasks t ON t.task_number = v.task_number\n")
                .append("JOIN mlvt_returnees r ON r.record_id = v.record_id;\n\n");
        List<Activity> ordered = activities().stream().sorted(Comparator.comparingInt(Activity::hoursAgo).reversed()).toList();
        List<String> activities = new ArrayList<>();
        for (int index = 0; index < ordered.size(); index++) {
            Activity activity = ordered.get(index);
            activities.add(row(String.valueOf(index), literal(activity.task()), literal(activity.action()), literal(activity.from()),
                    literal(activity.to()), literal(activity.remarks()), literal(activity.username()), timestamp(now.minusHours(activity.hoursAgo()))));
        }
        out.append("INSERT INTO task_activities (task_id, action, from_status, to_status, remarks, performed_by_id, created_at)\n")
                .append("SELECT t.id, v.action, v.from_status, v.to_status, v.remarks, u.id, v.created_at\nFROM (VALUES\n").append(rows(activities))
                .append(") AS v (ordinal, task_number, action, from_status, to_status, remarks, username, created_at)\n")
                .append("JOIN tasks t ON t.task_number = v.task_number\nLEFT JOIN users u ON u.username = v.username\nORDER BY v.ordinal;\n\n");
    }

    private List<Activity> activities() {
        List<Activity> activities = new ArrayList<>();
        for (TaskSeed task : tasks) {
            int created = task.createdHoursAgo();
            String remarks = task.rule() + " v2" + (task.previousTask() == null ? "" : ", follow-up to " + task.previousTask());
            activities.add(new Activity(task.number(), "CREATED", null, null, remarks, null, created));
            if (task.unassignedReason() != null) {
                activities.add(new Activity(task.number(), "UNASSIGNED", null, null, "Waiting for an admin: " + task.unassignedReason(), null, created));
                continue;
            }
            String commune = returnee(task.recordId()).commune();
            activities.add(new Activity(task.number(), "ASSIGNED", null, null, "Automatic: fewest open tasks in " + COMMUNE_NAMES.get(commune), null, created));
            String officer = task.officer();
            switch (task.number()) {
                case "TSK-00000003" -> {
                    activities.add(new Activity(task.number(), "STATUS_CHANGED", "PENDING", "IN_PROGRESS", null, officer, 26));
                    activities.add(new Activity(task.number(), "VISIT_SAVED", null, null, null, officer, 24));
                }
                case "TSK-00000004" -> {
                    activities.add(new Activity(task.number(), "STATUS_CHANGED", "PENDING", "IN_PROGRESS", null, officer, 50));
                    activities.add(new Activity(task.number(), "STATUS_CHANGED", "IN_PROGRESS", "ON_HOLD", "Phone switched off; neighbours say he is at the "
                            + "border market until next week", officer, 48));
                }
                case "TSK-00000005" -> {
                    activities.add(new Activity(task.number(), "STATUS_CHANGED", "PENDING", "IN_PROGRESS", null, officer, 720));
                    activities.add(new Activity(task.number(), "STATUS_CHANGED", "IN_PROGRESS", "COMPLETED", "Nobody at the address; the village chief "
                            + "does not know him", officer, 700));
                }
                case "TSK-00000006", "TSK-00000008" -> {
                    int finished = task.finishedHoursAgo();
                    activities.add(new Activity(task.number(), "STATUS_CHANGED", "PENDING", "IN_PROGRESS", null, officer, finished + 6));
                    activities.add(new Activity(task.number(), "VISIT_SAVED", null, null, null, officer, finished + 2));
                    activities.add(new Activity(task.number(), "VISIT_SUBMITTED", null, null, null, officer, finished));
                    activities.add(new Activity(task.number(), "STATUS_CHANGED", "IN_PROGRESS", "COMPLETED", null, officer, finished));
                    activities.add(new Activity(task.number(), "RESULTS_SENT", null, null, "Sent to MLVT: UPDATED", null, finished - 1));
                    if (task.number().equals("TSK-00000006")) {
                        activities.add(new Activity(task.number(), "RESULTS_SENT", null, null, "Sent to IDPOOR: UPDATED HH-120801-0001", null, finished - 1));
                    } else {
                        activities.add(new Activity(task.number(), "RESULTS_FAILED", null, null, "Could not send to IDPOOR after every retry", null, finished - 2));
                    }
                }
                case "TSK-00000011" -> {
                    activities.add(new Activity(task.number(), "STATUS_CHANGED", "PENDING", "IN_PROGRESS", null, officer, 310));
                    activities.add(new Activity(task.number(), "STATUS_CHANGED", "IN_PROGRESS", "COMPLETED", "Same person as TSK-00000006; registered "
                            + "under her mother's household", officer, 300));
                }
                default -> {
                }
            }
        }
        activities.add(new Activity("TSK-00000001", "RECORD_LINKED", null, null, "MLVT record MOCK-RET-014 received again for the same return", null, 59));
        activities.add(new Activity("TSK-00000002", "COMMENTED", null, null, "Brother uses a wheelchair; plan a longer visit", "officer.1208", 100));
        return activities;
    }

    private void visits(StringBuilder out) throws Exception {
        List<String> rows = new ArrayList<>();
        rows.add(visitRow("TSK-00000003", "officer.1208", 24, null, null));
        rows.add(visitRow("TSK-00000006", "officer.1208", 32, 30, "TSK-00000006:VISIT"));
        rows.add(visitRow("TSK-00000008", "officer.1203", 22, 20, "TSK-00000008:VISIT"));
        out.append("INSERT INTO task_visits (task_id, form_encrypted, saved_by_id, saved_at, submitted_at, photo_image_id, created_at, updated_at)\n")
                .append("SELECT t.id, v.form_encrypted, u.id, v.saved_at, v.submitted_at, i.id, v.saved_at, coalesce(v.submitted_at, v.saved_at)\n")
                .append("FROM (VALUES\n").append(rows(rows))
                .append(") AS v (task_number, form_encrypted, username, saved_at, submitted_at, file_name)\n")
                .append("JOIN tasks t ON t.task_number = v.task_number\nJOIN users u ON u.username = v.username\n")
                .append("LEFT JOIN images i ON i.file_name = v.file_name;\n\n");
    }

    private String visitRow(String taskNumber, String username, int savedHoursAgo, Integer submittedHoursAgo, String photoKey) throws Exception {
        return row(literal(taskNumber), encrypted(json(visitForm(taskNumber))), literal(username), timestamp(now.minusHours(savedHoursAgo)),
                submittedHoursAgo == null ? "NULL::timestamptz" : timestamp(now.minusHours(submittedHoursAgo)),
                literal(photoKey == null ? null : images.get(photoKey).fileName()));
    }

    private Map<String, Object> visitForm(String taskNumber) {
        TaskSeed task = tasks.stream().filter(candidate -> candidate.number().equals(taskNumber)).findFirst().orElseThrow();
        Returnee returnee = returnee(task.recordId());
        Map<String, Object> returneeUpdate = map("nationalId", returnee.nationalId(), "employmentStatus", "UNEMPLOYED", "phone", visitPhone(returnee),
                "address", address(returnee.addressLine1(), returnee.commune()));
        List<Object> members = task.householdId() == null
                ? List.of(member(new Member(returnee.nationalId(), returnee.nameKh(), returnee.nameEn(), returnee.sex(), returnee.dateOfBirth(), "HEAD",
                "SINGLE", "NONE")))
                : household(task.householdId()).members().stream().map(this::member).map(Object.class::cast).toList();
        Map<String, Object> household = map("householdId", task.householdId(), "members", members);
        List<Object> skills = switch (taskNumber) {
            case "TSK-00000006" -> List.of(map("code", "TAILOR", "otherText", null, "yearsExperience", 6), map("code", "COOK", "otherText", null,
                    "yearsExperience", 2));
            case "TSK-00000008" -> List.of(map("code", "CONSTRUCTION_WORKER", "otherText", null, "yearsExperience", 5));
            default -> List.of(map("code", "FACTORY_WORKER", "otherText", null, "yearsExperience", 3));
        };
        String notes = switch (taskNumber) {
            case "TSK-00000006" -> "Household of three; the eldest daughter sends some money from Phnom Penh. Asked for IDPoor reassessment.";
            case "TSK-00000008" -> "Lost his construction job in Thailand; wife sells vegetables. No income for two weeks.";
            default -> "First visit started; neighbour confirmed she lives here. Will come back with the household list.";
        };
        return map("returnee", returneeUpdate, "household", household, "skills", skills, "notes", notes);
    }

    private static String visitPhone(Returnee returnee) {
        return returnee.recordId().equals("MOCK-RET-006") ? "097300106" : returnee.phone();
    }

    private Map<String, Object> member(Member member) {
        return map("nationalId", member.nationalId(), "fullNameKh", member.nameKh(), "fullNameEn", member.nameEn(), "sex", member.sex(),
                "dateOfBirth", member.dateOfBirth() == null ? null : member.dateOfBirth().toString(), "relationshipToHead", member.relationship(),
                "maritalStatus", member.maritalStatus(), "disability", member.disability(), "vitalStatus", "ALIVE");
    }

    private static Map<String, Object> address(String line1, String commune) {
        return map("line1", line1, "provinceCode", commune == null ? null : commune.substring(0, 2),
                "districtCode", commune == null ? null : commune.substring(0, 4), "communeCode", commune, "villageCode", commune == null ? null : commune + "01");
    }

    private void submissions(StringBuilder out) throws Exception {
        List<String> rows = new ArrayList<>();
        rows.add(submissionRow("TSK-00000006", "MLVT", "SENT", null, "UPDATED", 29));
        rows.add(submissionRow("TSK-00000006", "IDPOOR", "SENT", null, "UPDATED HH-120801-0001", 29));
        rows.add(submissionRow("TSK-00000008", "MLVT", "SENT", null, "UPDATED", 19));
        rows.add(submissionRow("TSK-00000008", "IDPOOR", "FAILED", "ServiceUnavailable: 503 Service Unavailable: \"{\"result\":\"UNAVAILABLE\"}\"", null, 18));
        out.append("INSERT INTO submissions (task_id, target, transaction_id, payload_encrypted, status, last_error, response_summary, sent_at, ")
                .append("created_at, updated_at)\nSELECT t.id, v.target, v.transaction_id, v.payload_encrypted, v.status, v.last_error, v.response_summary, ")
                .append("v.sent_at, v.created_at, v.updated_at\nFROM (VALUES\n").append(rows(rows))
                .append(") AS v (task_number, target, transaction_id, payload_encrypted, status, last_error, response_summary, sent_at, created_at, updated_at)\n")
                .append("JOIN tasks t ON t.task_number = v.task_number;\n\n");
    }

    private String submissionRow(String taskNumber, String target, String status, String lastError, String summary, int settledHoursAgo) throws Exception {
        TaskSeed task = tasks.stream().filter(candidate -> candidate.number().equals(taskNumber)).findFirst().orElseThrow();
        OffsetDateTime created = now.minusHours(task.finishedHoursAgo());
        return row(literal(taskNumber), literal(target), literal(transactionId(target, taskNumber)), encrypted(json(envelope(task, target, created))),
                literal(status), literal(lastError), literal(summary), status.equals("SENT") ? timestamp(now.minusHours(settledHoursAgo)) : "NULL::timestamptz",
                timestamp(created), timestamp(now.minusHours(settledHoursAgo)));
    }

    private static String transactionId(String target, String taskNumber) {
        return "PONLEU-" + target + "-" + taskNumber;
    }

    private Map<String, Object> envelope(TaskSeed task, String target, OffsetDateTime sentAt) {
        Returnee returnee = returnee(task.recordId());
        Map<String, Object> form = visitForm(task.number());
        @SuppressWarnings("unchecked")
        Map<String, Object> update = (Map<String, Object>) form.get("returnee");
        @SuppressWarnings("unchecked")
        Map<String, Object> householdUpdate = (Map<String, Object>) form.get("household");
        Object record;
        List<Object> changes = new ArrayList<>();
        if (target.equals("MLVT")) {
            record = map("recordId", returnee.recordId(), "nationalId", returnee.nationalId(), "fullNameKh", returnee.nameKh(), "fullNameEn", returnee.nameEn(),
                    "sex", returnee.sex(), "dateOfBirth", returnee.dateOfBirth().toString(), "phone", update.get("phone"), "returnDate",
                    returnee.returnDate().toString(), "returnFrom", returnee.returnFrom(), "returnReason", returnee.returnReason(), "employmentStatus",
                    update.get("employmentStatus"), "address", update.get("address"), "skills", form.get("skills"), "updatedAt", sentAt.toString());
            if (!returnee.phone().equals(update.get("phone"))) {
                changes.add(map("reference", returnee.recordId(), "field", "phone", "from", returnee.phone(), "to", update.get("phone")));
            }
        } else {
            Household household = household(task.householdId());
            Map<String, Object> card = household.cardStatus() == null ? null
                    : map("status", household.cardStatus(), "level", household.cardLevel(), "expiresOn", household.cardExpiresOn().toString());
            Map<String, Object> assessment = map("status", household.assessmentStatus(), "reference", null, "lastAssessedOn",
                    household.lastAssessedOn() == null ? null : household.lastAssessedOn().toString());
            Map<String, Object> address = new LinkedHashMap<>(address(null, household.commune()));
            record = map("householdId", household.householdId(), "registrationStatus", household.registrationStatus(), "registrationUnit",
                    household.registrationUnit(), "equityCard", card, "assessment", assessment, "address", address, "members",
                    householdUpdate.get("members"), "updatedAt", sentAt.toString());
        }
        return map("transactionId", transactionId(target, task.number()), "sentAt", sentAt.toString(), "taskNumber", task.number(), "visitDate",
                sentAt.toLocalDate().toString(), "records", List.of(record), "changes", changes);
    }

    private void exchangeLogs(StringBuilder out) {
        List<String> rows = new ArrayList<>();
        for (Household household : households) {
            rows.add(row(literal("INBOUND"), literal("IDPOOR"), literal("MOCK-IDPOOR-0001"), literal(household.householdId()), literal(IDPOOR_FIELDS),
                    literal("ACCEPTED"), timestamp(now.minusHours(210))));
        }
        for (Returnee returnee : returnees) {
            rows.add(row(literal("INBOUND"), literal("MLVT"), literal(returnee.transaction()), literal(returnee.recordId()), literal(MLVT_FIELDS),
                    literal("ACCEPTED"), timestamp(now.minusHours(returnee.receivedHoursAgo()))));
        }
        rows.add(row(literal("INBOUND"), literal("MLVT"), literal("MOCK-MLVT-0001"), literal("MOCK-RET-BAD"), literal("recordId,fullNameEn,sex,updatedAt"),
                literal("REJECTED"), timestamp(now.minusHours(200))));
        rows.add(row(literal("INBOUND"), literal("MLVT"), literal("MOCK-MLVT-0002"), literal("MOCK-RET-006"), literal(MLVT_FIELDS), literal("DUPLICATE"),
                timestamp(now.minusHours(60))));
        rows.add(row(literal("OUTBOUND"), literal("MLVT"), literal(transactionId("MLVT", "TSK-00000006")), literal("MOCK-RET-006"),
                literal(fieldNames(envelope(task("TSK-00000006"), "MLVT", now))), literal("SENT"), timestamp(now.minusHours(29))));
        rows.add(row(literal("OUTBOUND"), literal("IDPOOR"), literal(transactionId("IDPOOR", "TSK-00000006")), literal("HH-120801-0001"),
                literal(fieldNames(envelope(task("TSK-00000006"), "IDPOOR", now))), literal("SENT"), timestamp(now.minusHours(29))));
        rows.add(row(literal("OUTBOUND"), literal("MLVT"), literal(transactionId("MLVT", "TSK-00000008")), literal("MOCK-RET-008"),
                literal(fieldNames(envelope(task("TSK-00000008"), "MLVT", now))), literal("SENT"), timestamp(now.minusHours(19))));
        rows.add(row(literal("OUTBOUND"), literal("IDPOOR"), literal(transactionId("IDPOOR", "TSK-00000008")), literal("HH-120307-0001"),
                literal(fieldNames(envelope(task("TSK-00000008"), "IDPOOR", now))), literal("FAILED"), timestamp(now.minusHours(18))));
        out.append("INSERT INTO exchange_logs (direction, data_source_id, transaction_id, record_reference, field_names, outcome, created_at)\n")
                .append("SELECT v.direction, ds.id, v.transaction_id, v.record_reference, v.field_names, v.outcome, v.created_at\nFROM (VALUES\n")
                .append(rows(rows)).append(") AS v (direction, source, transaction_id, record_reference, field_names, outcome, created_at)\n")
                .append("JOIN data_sources ds ON ds.code = v.source\nORDER BY v.created_at;\n\n");
    }

    private TaskSeed task(String number) {
        return tasks.stream().filter(candidate -> candidate.number().equals(number)).findFirst().orElseThrow();
    }

    @SuppressWarnings("unchecked")
    private static String fieldNames(Map<String, Object> envelope) {
        Set<String> names = new LinkedHashSet<>();
        collect(((List<Object>) envelope.get("records")).getFirst(), "", names);
        return String.join(",", names);
    }

    @SuppressWarnings("unchecked")
    private static void collect(Object node, String path, Set<String> names) {
        if (node == null) {
            return;
        }
        if (node instanceof List<?> list) {
            list.forEach(item -> collect(item, path + "[]", names));
            return;
        }
        if (!(node instanceof Map<?, ?> map)) {
            names.add(path);
            return;
        }
        ((Map<String, Object>) map).forEach((key, value) -> collect(value, path.isEmpty() ? key : path + "." + key, names));
    }

    private void jobs(StringBuilder out) {
        List<String> match = new ArrayList<>();
        for (Returnee returnee : returnees) {
            OffsetDateTime received = now.minusHours(returnee.receivedHoursAgo());
            boolean failed = returnee.recordId().equals("MOCK-RET-016");
            match.add(row(literal(returnee.recordId()), literal(failed ? "FAILED" : "SUCCEEDED"), failed ? "4" : "1",
                    literal(failed ? "Household lookup timed out after 10000 ms" : null), timestamp(received),
                    timestamp(received.plusMinutes(failed ? 4 : 1))));
        }
        out.append("INSERT INTO processing_jobs (job_type, mlvt_returnee_id, status, attempts, max_attempts, next_run_at, last_error, created_at, completed_at)\n")
                .append("SELECT 'MATCH_RETURNEE', r.id, v.status, v.attempts, 4, v.created_at, v.last_error, v.created_at, v.completed_at\nFROM (VALUES\n")
                .append(rows(match)).append(") AS v (record_id, status, attempts, last_error, created_at, completed_at)\n")
                .append("JOIN mlvt_returnees r ON r.record_id = v.record_id;\n\n");
        List<String> send = List.of(
                row(literal(transactionId("MLVT", "TSK-00000006")), literal("SUCCEEDED"), "1", literal(null), timestamp(now.minusHours(30)),
                        timestamp(now.minusHours(29))),
                row(literal(transactionId("IDPOOR", "TSK-00000006")), literal("SUCCEEDED"), "1", literal(null), timestamp(now.minusHours(30)),
                        timestamp(now.minusHours(29))),
                row(literal(transactionId("MLVT", "TSK-00000008")), literal("SUCCEEDED"), "1", literal(null), timestamp(now.minusHours(20)),
                        timestamp(now.minusHours(19))),
                row(literal(transactionId("IDPOOR", "TSK-00000008")), literal("FAILED"), "4",
                        literal("ServiceUnavailable: 503 Service Unavailable: \"{\"result\":\"UNAVAILABLE\"}\""), timestamp(now.minusHours(20)),
                        timestamp(now.minusHours(18))));
        out.append("INSERT INTO processing_jobs (job_type, submission_id, status, attempts, max_attempts, next_run_at, last_error, created_at, completed_at)\n")
                .append("SELECT 'SEND_SUBMISSION', s.id, v.status, v.attempts, 4, v.created_at, v.last_error, v.created_at, v.completed_at\nFROM (VALUES\n")
                .append(rows(send)).append(") AS v (transaction_id, status, attempts, last_error, created_at, completed_at)\n")
                .append("JOIN submissions s ON s.transaction_id = v.transaction_id;\n\n");
    }

    private static Map<String, Object> map(Object... pairs) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int index = 0; index < pairs.length; index += 2) {
            map.put((String) pairs[index], pairs[index + 1]);
        }
        return map;
    }

    private static String json(Object value) {
        if (value == null) {
            return "null";
        }
        if (value instanceof String text) {
            StringBuilder out = new StringBuilder("\"");
            for (char c : text.toCharArray()) {
                switch (c) {
                    case '"' -> out.append("\\\"");
                    case '\\' -> out.append("\\\\");
                    case '\n' -> out.append("\\n");
                    default -> {
                        if (c < 0x20) {
                            out.append(String.format("\\u%04x", (int) c));
                        } else {
                            out.append(c);
                        }
                    }
                }
            }
            return out.append('"').toString();
        }
        if (value instanceof Number || value instanceof Boolean) {
            return value.toString();
        }
        if (value instanceof Map<?, ?> map) {
            return map.entrySet().stream().map(entry -> json(entry.getKey().toString()) + ":" + json(entry.getValue()))
                    .collect(Collectors.joining(",", "{", "}"));
        }
        if (value instanceof List<?> list) {
            return list.stream().map(GenerateMockData::json).collect(Collectors.joining(",", "[", "]"));
        }
        throw new IllegalArgumentException("Cannot write " + value.getClass());
    }

    private static String row(String... values) {
        return "(" + String.join(", ", values) + ")";
    }

    private static String rows(List<String> rows) {
        return "    " + String.join(",\n    ", rows) + "\n";
    }

    private static String literal(String value) {
        return value == null ? "NULL::text" : "'" + value.replace("'", "''") + "'";
    }

    private static String date(LocalDate value) {
        return value == null ? "NULL::date" : "DATE '" + value + "'";
    }

    private static String timestamp(OffsetDateTime value) {
        return "TIMESTAMPTZ '" + value + "'";
    }

    private String encrypted(String plain) throws Exception {
        return plain == null ? "NULL::bytea" : "decode('" + HexFormat.of().formatHex(encrypt(plain.getBytes(StandardCharsets.UTF_8))) + "', 'hex')";
    }

    private String nationalIdHash(String nationalId) throws Exception {
        if (nationalId == null) {
            return "NULL::text";
        }
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(hashKey);
        String normalized = nationalId.replaceAll("[^0-9A-Za-z]", "").toUpperCase(Locale.ROOT);
        return literal(HexFormat.of().formatHex(mac.doFinal(normalized.getBytes(StandardCharsets.UTF_8))));
    }

    private byte[] encrypt(byte[] plain) throws Exception {
        byte[] iv = new byte[12];
        RANDOM.nextBytes(iv);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, encryptionKey, new GCMParameterSpec(128, iv));
        byte[] sealed = cipher.doFinal(plain);
        return ByteBuffer.allocate(iv.length + sealed.length).put(iv).put(sealed).array();
    }

    private static byte[] hmac(byte[] secret, String purpose) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret, "HmacSHA256"));
        return mac.doFinal(purpose.getBytes(StandardCharsets.UTF_8));
    }

    private static String sha256(byte[] content) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
    }

    private static Map<String, String> readEnv(Path file) throws Exception {
        Map<String, String> env = new HashMap<>();
        for (String line : Files.readAllLines(file)) {
            int equals = line.indexOf('=');
            if (line.isBlank() || line.startsWith("#") || equals < 1) {
                continue;
            }
            String value = line.substring(equals + 1).trim();
            if (value.length() >= 2 && (value.startsWith("\"") && value.endsWith("\"") || value.startsWith("'") && value.endsWith("'"))) {
                value = value.substring(1, value.length() - 1);
            }
            env.put(line.substring(0, equals).trim(), value);
        }
        System.getenv().forEach((name, value) -> {
            if (env.containsKey(name) || name.equals("STORAGE_PATH")) {
                env.put(name, value);
            }
        });
        return env;
    }

    private static String required(Map<String, String> env, String name) {
        String value = env.get(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(name + " is missing from the env file");
        }
        return value;
    }

    private static String bcrypt(String password, Path envDirectory) throws Exception {
        try (URLClassLoader loader = new URLClassLoader(new URL[] {cryptoJar(envDirectory).toUri().toURL()})) {
            Class<?> bcrypt = loader.loadClass("org.springframework.security.crypto.bcrypt.BCrypt");
            Object salt = bcrypt.getMethod("gensalt").invoke(null);
            return (String) bcrypt.getMethod("hashpw", String.class, String.class).invoke(null, password, salt);
        }
    }

    private static Path cryptoJar(Path envDirectory) throws Exception {
        Path repository = Path.of(System.getProperty("user.home"), ".m2", "repository", "org", "springframework", "security", "spring-security-crypto");
        if (Files.isDirectory(repository)) {
            try (Stream<Path> versions = Files.list(repository)) {
                Path found = versions.map(version -> version.resolve("spring-security-crypto-" + version.getFileName() + ".jar"))
                        .filter(Files::exists).max(Comparator.comparing(Path::toString)).orElse(null);
                if (found != null) {
                    return found;
                }
            }
        }
        Path engine = envDirectory.resolve("ponleu-engine.jar");
        if (Files.exists(engine)) {
            try (ZipFile archive = new ZipFile(engine.toFile())) {
                ZipEntry entry = archive.stream()
                        .filter(candidate -> candidate.getName().matches("BOOT-INF/lib/spring-security-crypto-[^/]+\\.jar"))
                        .findFirst().orElseThrow(() -> new IllegalStateException("spring-security-crypto is missing from " + engine));
                Path extracted = Files.createTempFile("spring-security-crypto", ".jar");
                extracted.toFile().deleteOnExit();
                try (InputStream in = archive.getInputStream(entry)) {
                    Files.copy(in, extracted, StandardCopyOption.REPLACE_EXISTING);
                }
                return extracted;
            }
        }
        throw new IllegalStateException("No spring-security-crypto found: build the backend once, or put ponleu-engine.jar next to the env file");
    }
}
