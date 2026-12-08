import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.MemoryCacheImageOutputStream;

public class MockCamdxData {

    record Address(String province, String district, String commune, String village, String text) {
    }

    record Returnee(String recordId, String nationalId, String nameKh, String nameEn, String sex, String dateOfBirth,
                    String phone, String returnDate, String returnReason, String employmentStatus, Address address,
                    String updatedAt, boolean images) {
    }

    record Member(String nationalId, String nameKh, String nameEn, String sex, String dateOfBirth, String relationshipToHead,
                  String maritalStatus, String disability) {
    }

    record Household(String householdId, String registrationStatus, String registrationUnit, String cardStatus, String cardLevel,
                     String cardExpiresOn, String assessmentStatus, String assessmentReference, String lastAssessedOn,
                     Address address, String updatedAt, List<Member> members) {
    }

    private static final String RETURN_UPDATED = "2026-11-25T10:00:00+07:00";
    private static final String IDPOOR_UPDATED = "2026-11-20T09:00:00+07:00";

    static String id(int number) {
        return String.format("1000000000%02d", number);
    }

    static Address at(String commune, String village, String text) {
        return commune == null ? null
                : new Address(commune.substring(0, 2), commune.substring(0, 4), commune, village, text);
    }

    static Returnee returnee(String recordId, String nationalId, String nameKh, String nameEn, String sex, String dateOfBirth,
                             String phone, String returnDate, String returnReason, String employment, Address address) {
        return new Returnee(recordId, nationalId, nameKh, nameEn, sex, dateOfBirth, phone, returnDate, returnReason, employment,
                address, RETURN_UPDATED, nationalId != null);
    }

    static Member member(String nationalId, String nameKh, String nameEn, String sex, String dateOfBirth, String relationship,
                         String marital, String disability) {
        return new Member(nationalId, nameKh, nameEn, sex, dateOfBirth, relationship, marital, disability);
    }

    static Household household(String householdId, String registration, String cardStatus, String cardLevel, String cardExpiresOn,
                               String assessmentStatus, String assessmentReference, String lastAssessedOn, Address address,
                               List<Member> members) {
        return new Household(householdId, registration, "HOUSEHOLD", cardStatus, cardLevel, cardExpiresOn, assessmentStatus,
                assessmentReference, lastAssessedOn, address, IDPOOR_UPDATED, members);
    }

    static List<Returnee> firstReturnees() {
        Address ouThum = at("010201", "01020101", "House 12, Ou Thum");
        Address khtumReay = at("010202", "01020201", "Near Khtum Reay Lech pagoda");
        List<Returnee> returnees = new ArrayList<>(List.of(
                returnee("RET001", id(1), "សុខ ដារ៉ា", "Sok Dara", "M", "1992-03-14", "012345601", "2026-11-25", "JOB_LOSS", "UNEMPLOYED", ouThum),
                returnee("RET002", id(2), "ចាន់ សុខា", "Chan Sokha", "M", "1990-05-02", "012345602", "2026-11-25", "BORDER_CONFLICT", "UNEMPLOYED", khtumReay),
                returnee("RET003", id(3), "ចាន់ វណ្ណា", "Chan Vanna", "M", "1994-09-18", "012345603", "2026-11-25", "BORDER_CONFLICT", "UNEMPLOYED", khtumReay),
                returnee("RET004", id(4), "ហេង រិទ្ធី", "Heng Rithy", "M", "1988-01-20", "012345604", "2026-11-25", "CONTRACT_ENDED", "EMPLOYED", at("020101", "02010101", "Thmei village")),
                returnee("RET005", id(5), "ជា ស្រីមុំ", "Chea Srey Mom", "F", "1985-11-11", "012345605", "2026-11-25", "JOB_LOSS", "UNEMPLOYED", at("020102", "02010201", "Post Kantueu village")),
                returnee("RET006", id(6), "គឹម សុភ័ក្ត្រ", "Kim Sopheak", "M", "1991-07-07", "012345606", "2026-11-25", "BORDER_CONFLICT", "UNEMPLOYED", at("170101", "17010101", "Prasat village")),
                returnee("RET007", id(7), "លឹម សំណាង", "Lim Samnang", "M", "1987-02-28", "012345607", "2026-11-25", "JOB_LOSS", "UNEMPLOYED", at("170102", "17010201", "Roka village")),
                returnee("RET008", id(8), "ទូច ស្រីពៅ", "Touch Sreypov", "F", "1996-04-04", "012345608", "2026-11-25", "CONTRACT_ENDED", "UNKNOWN", at("220101", "22010101", "Kaoh Thmei village")),
                returnee("RET009", id(9), "កែវ វីរៈ", "Keo Vireak", "M", "1993-12-12", "012345609", "2026-11-25", "BORDER_CONFLICT", "UNEMPLOYED", at("220103", "22010301", "Trapeang Tav village")),
                returnee("RET010", null, "ឆាយ សុភា", "Chhay Sophea", "F", "1995-06-15", "012345610", "2026-11-25", "JOB_LOSS", "UNEMPLOYED", at("240101", "24010101", "Pahi Tboung village")),
                returnee("RET011", id(11), "ផាន បូរី", "Phan Borey", "M", "1989-08-08", "012345611", "2026-11-25", "BORDER_CONFLICT", "UNEMPLOYED", at("240102", "24010201", "Khlong village")),
                returnee("RET012", id(12), "ម៉ៅ ពិសិដ្ឋ", "Mao Piseth", "M", "1990-10-10", "012345612", "2026-11-25", "CONTRACT_ENDED", "EMPLOYED", ouThum),
                returnee("RET013", id(13), "យឹម សុវណ្ណ", "Yim Sovann", "M", "1986-03-03", "012345613", "2025-07-20", "CONTRACT_ENDED", "EMPLOYED", khtumReay),
                returnee("RET014", id(14), "នៅ ស្រីនិច", "Nov Sreynich", "F", "1998-02-14", "012345614", "2025-08-10", "BORDER_CONFLICT", "UNEMPLOYED", at("020101", "02010101", "Thmei village")),
                returnee("RET015", id(15), "អ៊ុក ចិន្តា", "Ouk Chenda", "F", "1984-09-09", "012345615", "2026-11-25", "JOB_LOSS", "UNEMPLOYED", at("020102", "02010201", "Post Kantueu village")),
                returnee("RET016", id(16), "ពេជ្រ រចនា", "Pich Rachana", "F", "1997-01-01", "012345616", "2026-11-25", "JOB_LOSS", "UNEMPLOYED",
                        new Address(null, null, "999999", null, null)),
                returnee("RET017", id(17), "សន ឌីណា", "Sorn Dina", "M", "1991-04-21", "012345617", "2026-11-25", "DEPORTED", "UNEMPLOYED", at("120101", "12010101", "Phum Muoy, Tonle Basak")),
                returnee("RET018", id(18), "មាន រដ្ឋា", "Mean Rotha", "M", "1994-11-30", "012345618", "2026-11-25", "JOB_LOSS", "UNEMPLOYED", null),
                returnee("RET019", id(19), "សេង កញ្ញា", "Seng Kanha", "F", "1999-05-05", "012345619", "2026-11-25", "JOB_LOSS", "UNEMPLOYED", at("010201", "01020102", "Phnum village")),
                returnee("RET020", "100000000091", "សុខ ដារ៉ា", "Sok Dara", "M", "1992-03-14", "012345601", "2026-11-25", "JOB_LOSS", "UNEMPLOYED", ouThum)));
        returnees.add(returnees.get(18));
        return returnees;
    }

    static List<Returnee> updatedReturnees(List<Returnee> first) {
        Returnee unchanged = first.get(0);
        Returnee rotated = first.get(4);
        Returnee moved = first.get(6);
        Returnee lostJob = first.get(3);
        return List.of(
                unchanged,
                new Returnee(rotated.recordId(), rotated.nationalId(), rotated.nameKh(), rotated.nameEn(), rotated.sex(), rotated.dateOfBirth(),
                        "098765405", rotated.returnDate(), rotated.returnReason(), rotated.employmentStatus(), rotated.address(),
                        "2026-11-27T09:00:00+07:00", true),
                new Returnee(moved.recordId(), moved.nationalId(), moved.nameKh(), moved.nameEn(), moved.sex(), moved.dateOfBirth(),
                        moved.phone(), moved.returnDate(), moved.returnReason(), moved.employmentStatus(),
                        at("170101", "17010101", "Staying with relatives, Prasat village"), "2026-11-27T09:00:00+07:00", true),
                new Returnee(lostJob.recordId(), lostJob.nationalId(), lostJob.nameKh(), lostJob.nameEn(), lostJob.sex(), lostJob.dateOfBirth(),
                        lostJob.phone(), lostJob.returnDate(), "JOB_LOSS", "UNEMPLOYED", lostJob.address(), "2026-11-27T09:00:00+07:00", true));
    }

    static List<Household> firstHouseholds() {
        return List.of(
                household("HH001", "REGISTERED", "EXPIRED", "POOR_2", "2026-06-30", "COMPLETED", "ASM001", "2024-06-15", at("010201", "01020101", null), List.of(
                        member(id(51), "ចាន់ ស្រីមុំ", "Chan Sreymom", "F", "1968-01-02", "HEAD", "WIDOWED", "NONE"),
                        member(id(1), "សុខ ដារ៉ា", "Sok Dara", "M", "1992-03-14", "CHILD", "SINGLE", "NONE"),
                        member(null, "សុខ ពិសី", "Sok Pisey", "F", "2014-08-20", "CHILD", "SINGLE", "NONE"))),
                household("HH002", "NOT_REGISTERED", null, null, null, "NOT_ASSESSED", null, null, at("010202", "01020201", null), List.of(
                        member(id(2), "ចាន់ សុខា", "Chan Sokha", "M", "1990-05-02", "HEAD", "MARRIED", "NONE"),
                        member(id(52), "មក ស្រីលក្ខ", "Mok Sreyleak", "F", "1992-02-10", "SPOUSE", "MARRIED", "NONE"),
                        member(id(3), "ចាន់ វណ្ណា", "Chan Vanna", "M", "1994-09-18", "SIBLING", "SINGLE", "NONE"),
                        member(id(53), "ចាន់ បុប្ផា", "Chan Bopha", "F", "1958-07-01", "PARENT", "WIDOWED", "NONE"))),
                household("HH004", "REGISTERED", "ACTIVE", "POOR_2", "2028-10-01", "COMPLETED", "ASM004-01", "2026-10-01", at("020101", "02010101", null), List.of(
                        member(id(4), "ហេង រិទ្ធី", "Heng Rithy", "M", "1988-01-20", "HEAD", "MARRIED", "NONE"),
                        member(id(54), "សុខ ចន្ទា", "Sok Chanthea", "F", "1990-03-15", "SPOUSE", "MARRIED", "NONE"))),
                household("HH005", "REGISTERED", "ACTIVE", "POOR_1", "2028-10-01", "COMPLETED", "ASM005-01", "2026-10-01", at("020102", "02010201", null), List.of(
                        member(id(5), "ជា ស្រីមុំ", "Chea Srey Mom", "F", "1985-11-11", "HEAD", "DIVORCED", "NONE"),
                        member(null, "ជា វិចិត្រ", "Chea Vichet", "M", "2012-05-05", "CHILD", "SINGLE", "NONE"))),
                household("HH006", "REGISTERED", "ACTIVE", "POOR_2", "2027-08-15", "PENDING", "ASM006-PENDING", "2024-08-15", at("170101", "17010101", null), List.of(
                        member(id(6), "គឹម សុភ័ក្ត្រ", "Kim Sopheak", "M", "1991-07-07", "HEAD", "MARRIED", "NONE"))),
                household("HH007", "REGISTERED", "EXPIRED", "POOR_1", "2025-05-10", "COMPLETED", "ASM007-01", "2023-05-10", at("170102", "17010201", null), List.of(
                        member(id(7), "លឹម សំណាង", "Lim Samnang", "M", "1987-02-28", "HEAD", "MARRIED", "NONE"),
                        member(id(57), "លឹម សុធា", "Lim Sothea", "F", "1989-06-06", "SPOUSE", "MARRIED", "NONE"),
                        member(id(58), "លឹម ចាន់", "Lim Chan", "M", "1950-01-15", "PARENT", "WIDOWED", "SEVERE"))),
                household("HH008", "REGISTERED", "ACTIVE", "POOR_2", "2028-10-01", "COMPLETED", "ASM008-01", "2026-10-01", at("220101", "22010101", null), List.of(
                        member(id(8), "ទូច ស្រីពៅ", "Touch Sreypov", "F", "1996-04-04", "HEAD", "SINGLE", "NONE"))),
                household("HH011", "NOT_REGISTERED", null, null, null, "NOT_ASSESSED", null, null, at("240102", "24010201", null), List.of(
                        member(id(11), "ផាន បូរី", "Phan Borey", "M", "1989-08-08", "HEAD", "MARRIED", "NONE"),
                        member(id(61), "ស៊ុន ស្រីនាង", "Sun Sreyneang", "F", "1991-09-09", "SPOUSE", "MARRIED", "MODERATE"))),
                household("HH012", "REGISTERED", "ACTIVE", "POOR_2", "2028-09-01", "COMPLETED", "ASM012-02", "2026-09-01", at("010202", "01020201", null), List.of(
                        member(id(12), "ម៉ៅ ពិសិដ្ឋ", "Mao Piseth", "M", "1991-10-10", "HEAD", "SINGLE", "NONE"))),
                household("HH013", "REGISTERED", "ACTIVE", "POOR_2", "2028-10-01", "COMPLETED", "ASM013-01", "2026-10-01", at("010202", "01020201", null), List.of(
                        member(id(13), "យឹម សុវណ្ណ", "Yim Sovann", "M", "1986-03-03", "HEAD", "MARRIED", "NONE"))),
                household("HH014", "NOT_REGISTERED", null, null, null, "NOT_ASSESSED", null, null, at("020101", "02010101", null), List.of(
                        member(id(14), "នៅ ស្រីនិច", "Nov Sreynich", "F", "1998-02-14", "HEAD", "SINGLE", "NONE"))),
                household("HH015", "REGISTERED", "ACTIVE", "POOR_2", "2026-05-01", "COMPLETED", "ASM015-OLD", "2024-05-01", at("020102", "02010201", null), List.of(
                        member(id(15), "អ៊ុក ចិន្តា", "Ouk Chenda", "F", "1984-09-09", "HEAD", "MARRIED", "NONE"),
                        member(id(65), "ហុង សុភា", "Hong Sophea", "M", "1982-12-12", "SPOUSE", "MARRIED", "NONE"))),
                household("HH016", "NOT_REGISTERED", null, null, null, "NOT_ASSESSED", null, null, null, List.of(
                        member(id(16), "ពេជ្រ រចនា", "Pich Rachana", "F", "1997-01-01", "HEAD", "SINGLE", "NONE"))),
                household("HH017", "NOT_REGISTERED", null, null, null, "NOT_ASSESSED", null, null, at("220103", "22010301", null), List.of(
                        member(id(67), "រិន វុទ្ធី", "Rin Vuthy", "M", "1980-04-04", "HEAD", "MARRIED", "NONE"))),
                household("HH019", "REGISTERED", "ACTIVE", "AT_RISK", "2027-01-10", "COMPLETED", "ASM019-01", "2025-01-10", at("010201", "01020102", null), List.of(
                        member(id(19), "សេង កញ្ញា", "Seng Kanha", "F", "1999-05-05", "HEAD", "SINGLE", "NONE"))));
    }

    static List<Household> lateHouseholds() {
        return List.of(new Household("HH009", "NOT_REGISTERED", "HOUSEHOLD", null, null, null, "NOT_ASSESSED", null, null,
                at("220103", "22010301", null), "2026-11-26T09:00:00+07:00", List.of(
                member(id(9), "កែវ វីរៈ", "Keo Vireak", "M", "1993-12-12", "HEAD", "MARRIED", "NONE"),
                member(id(59), "ស៊ឹម ស្រីអូន", "Sim Sreyoun", "F", "1995-03-03", "SPOUSE", "MARRIED", "NONE"))));
    }

    static Map<String, Object> image(BufferedImage picture) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        ImageWriteParam parameters = writer.getDefaultWriteParam();
        parameters.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        parameters.setCompressionQuality(0.7f);
        try (MemoryCacheImageOutputStream output = new MemoryCacheImageOutputStream(bytes)) {
            writer.setOutput(output);
            writer.write(null, new IIOImage(picture, null, null), parameters);
        }
        writer.dispose();
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("contentType", "image/jpeg");
        map.put("data", Base64.getEncoder().encodeToString(bytes.toByteArray()));
        return map;
    }

    static Graphics2D canvas(BufferedImage picture, Color background) {
        Graphics2D graphics = picture.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        graphics.setColor(background);
        graphics.fillRect(0, 0, picture.getWidth(), picture.getHeight());
        return graphics;
    }

    static String initials(String name) {
        StringBuilder letters = new StringBuilder();
        for (String word : name.split(" ")) {
            letters.append(word.charAt(0));
        }
        return letters.toString();
    }

    static void face(Graphics2D graphics, int x, int y, int width, int height, String name) {
        graphics.setColor(new Color(200, 205, 215));
        graphics.fillRect(x, y, width, height);
        graphics.setColor(new Color(150, 158, 172));
        graphics.fillOval(x + width / 4, y + height / 8, width / 2, width / 2);
        graphics.fillRoundRect(x + width / 8, y + height * 5 / 8, width * 3 / 4, height / 2, 30, 30);
        graphics.setColor(Color.WHITE);
        graphics.setFont(new Font(Font.SANS_SERIF, Font.BOLD, width / 4));
        graphics.drawString(initials(name), x + width / 3 - 4, y + height / 8 + width / 3);
    }

    static void stamp(Graphics2D graphics, int width, int height) {
        graphics.setColor(new Color(200, 30, 30, 140));
        graphics.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 22));
        graphics.rotate(-0.35, width / 2.0, height / 2.0);
        graphics.drawString("SAMPLE  NOT A REAL ID CARD", width / 2 - 170, height / 2 + 8);
        graphics.rotate(0.35, width / 2.0, height / 2.0);
    }

    static BufferedImage photo(Returnee returnee) {
        BufferedImage picture = new BufferedImage(160, 200, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = canvas(picture, new Color(235, 238, 243));
        face(graphics, 10, 10, 140, 160, returnee.nameEn());
        graphics.setColor(new Color(200, 30, 30));
        graphics.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
        graphics.drawString("SAMPLE PHOTO", 32, 192);
        graphics.dispose();
        return picture;
    }

    static BufferedImage cardFront(Returnee returnee) {
        BufferedImage picture = new BufferedImage(420, 264, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = canvas(picture, new Color(222, 236, 250));
        graphics.setColor(new Color(31, 56, 100));
        graphics.fillRect(0, 0, 420, 36);
        graphics.setColor(Color.WHITE);
        graphics.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 15));
        graphics.drawString("KINGDOM OF CAMBODIA  IDENTITY CARD", 22, 24);
        face(graphics, 18, 52, 110, 140, returnee.nameEn());
        graphics.setColor(new Color(30, 30, 30));
        graphics.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        graphics.drawString("ID No.  " + returnee.nationalId(), 145, 72);
        graphics.drawString("Name    " + returnee.nameEn().toUpperCase(), 145, 98);
        graphics.drawString("Sex     " + returnee.sex(), 145, 124);
        graphics.drawString("Born    " + returnee.dateOfBirth(), 145, 150);
        graphics.drawString("Expires 2031-12-31", 145, 176);
        stamp(graphics, 420, 264);
        graphics.dispose();
        return picture;
    }

    static BufferedImage cardBack(Returnee returnee) {
        BufferedImage picture = new BufferedImage(420, 264, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = canvas(picture, new Color(234, 240, 247));
        graphics.setColor(new Color(30, 30, 30));
        graphics.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        String place = returnee.address() == null || returnee.address().text() == null ? "Address not recorded" : returnee.address().text();
        graphics.drawString("Address  " + place, 22, 40);
        graphics.drawString("Issued   2021-12-31", 22, 66);
        graphics.setStroke(new BasicStroke(2));
        for (int x = 22; x < 398; x += 6) {
            int height = (x * 7 + returnee.nationalId().hashCode()) % 3 == 0 ? 44 : 32;
            graphics.drawLine(x, 200 - height, x, 200);
        }
        graphics.drawString(returnee.nationalId(), 22, 222);
        stamp(graphics, 420, 264);
        graphics.dispose();
        return picture;
    }

    static Map<String, Object> address(Address address, boolean withText) {
        if (address == null) {
            return null;
        }
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("provinceCode", address.province());
        map.put("districtCode", address.district());
        map.put("communeCode", address.commune());
        map.put("villageCode", address.village());
        if (withText) {
            map.put("addressText", address.text());
        }
        return map;
    }

    static Map<String, Object> returneeJson(Returnee returnee) throws IOException {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("recordId", returnee.recordId());
        map.put("nationalId", returnee.nationalId());
        map.put("fullNameKh", returnee.nameKh());
        map.put("fullNameEn", returnee.nameEn());
        map.put("sex", returnee.sex());
        map.put("dateOfBirth", returnee.dateOfBirth());
        map.put("phone", returnee.phone());
        if (returnee.images()) {
            map.put("photo", image(photo(returnee)));
            Map<String, Object> card = new LinkedHashMap<>();
            card.put("front", image(cardFront(returnee)));
            card.put("back", image(cardBack(returnee)));
            map.put("nationalIdCard", card);
        } else {
            map.put("photo", null);
            map.put("nationalIdCard", null);
        }
        map.put("returnDate", returnee.returnDate());
        map.put("returnFrom", "TH");
        map.put("returnReason", returnee.returnReason());
        map.put("employmentStatus", returnee.employmentStatus());
        map.put("address", address(returnee.address(), true));
        map.put("updatedAt", returnee.updatedAt());
        return map;
    }

    static Map<String, Object> householdJson(Household household) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("householdId", household.householdId());
        map.put("registrationStatus", household.registrationStatus());
        map.put("registrationUnit", household.registrationUnit());
        if (household.cardStatus() == null) {
            map.put("equityCard", null);
        } else {
            Map<String, Object> card = new LinkedHashMap<>();
            card.put("status", household.cardStatus());
            card.put("level", household.cardLevel());
            card.put("expiresOn", household.cardExpiresOn());
            map.put("equityCard", card);
        }
        Map<String, Object> assessment = new LinkedHashMap<>();
        assessment.put("status", household.assessmentStatus());
        assessment.put("reference", household.assessmentReference());
        assessment.put("lastAssessedOn", household.lastAssessedOn());
        map.put("assessment", assessment);
        map.put("address", address(household.address(), false));
        List<Object> members = new ArrayList<>();
        for (Member member : household.members()) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("nationalId", member.nationalId());
            entry.put("fullNameKh", member.nameKh());
            entry.put("fullNameEn", member.nameEn());
            entry.put("sex", member.sex());
            entry.put("dateOfBirth", member.dateOfBirth());
            entry.put("relationshipToHead", member.relationshipToHead());
            entry.put("maritalStatus", member.maritalStatus());
            entry.put("disability", member.disability());
            entry.put("vitalStatus", "ALIVE");
            members.add(entry);
        }
        map.put("members", members);
        map.put("updatedAt", household.updatedAt());
        return map;
    }

    static Map<String, Object> envelope(String transactionId, String sentAt, List<Object> records) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("transactionId", transactionId);
        map.put("sentAt", sentAt);
        map.put("records", records);
        return map;
    }

    static void json(StringBuilder out, Object value, String indent) {
        switch (value) {
            case null -> out.append("null");
            case String text -> string(out, text);
            case Number number -> out.append(number);
            case Boolean flag -> out.append(flag);
            case Map<?, ?> map -> {
                out.append("{\n");
                int index = 0;
                for (Map.Entry<?, ?> entry : map.entrySet()) {
                    out.append(indent).append("  ");
                    string(out, entry.getKey().toString());
                    out.append(": ");
                    json(out, entry.getValue(), indent + "  ");
                    out.append(++index < map.size() ? ",\n" : "\n");
                }
                out.append(indent).append("}");
            }
            case List<?> list -> {
                out.append("[\n");
                for (int index = 0; index < list.size(); index++) {
                    out.append(indent).append("  ");
                    json(out, list.get(index), indent + "  ");
                    out.append(index + 1 < list.size() ? ",\n" : "\n");
                }
                out.append(indent).append("]");
            }
            default -> throw new IllegalArgumentException("Unsupported value " + value);
        }
    }

    static void string(StringBuilder out, String text) {
        out.append('"');
        for (char character : text.toCharArray()) {
            switch (character) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                default -> out.append(character);
            }
        }
        out.append('"');
    }

    static void write(Path file, Map<String, Object> content) throws IOException {
        StringBuilder out = new StringBuilder();
        json(out, content, "");
        Files.createDirectories(file.getParent());
        Files.writeString(file, out.append('\n'), StandardCharsets.UTF_8);
        System.out.println(file + " (" + Files.size(file) / 1024 + " KB)");
    }

    static List<Object> returneeRecords(List<Returnee> returnees) throws IOException {
        List<Object> records = new ArrayList<>();
        for (Returnee returnee : returnees) {
            records.add(returneeJson(returnee));
        }
        return records;
    }

    public static void main(String[] arguments) throws IOException {
        Path root = Path.of(arguments.length > 0 ? arguments[0] : "data/mock");
        List<Returnee> first = firstReturnees();
        write(root.resolve("idpoor/01-households.json"), envelope("CAMDX-IDPOOR-20261120-0001", "2026-11-20T09:00:00+07:00",
                new ArrayList<>(firstHouseholds().stream().map(MockCamdxData::householdJson).toList())));
        write(root.resolve("mlvt/01-returnees.json"), envelope("CAMDX-MLVT-20261125-0001", "2026-11-25T10:00:00+07:00",
                returneeRecords(first)));
        write(root.resolve("idpoor/02-late-household.json"), envelope("CAMDX-IDPOOR-20261126-0002", "2026-11-26T09:00:00+07:00",
                new ArrayList<>(lateHouseholds().stream().map(MockCamdxData::householdJson).toList())));
        write(root.resolve("mlvt/02-updates.json"), envelope("CAMDX-MLVT-20261127-0002", "2026-11-27T09:00:00+07:00",
                returneeRecords(updatedReturnees(first))));
    }
}
