package com.ponleu.enums;

public enum SkillCode {
    CONSTRUCTION_WORKER("9313", "Building construction labourers"),
    ELECTRICIAN("7411", "Building and related electricians"),
    PLUMBER("7126", "Plumbers and pipe fitters"),
    MECHANIC("7231", "Motor vehicle mechanics and repairers"),
    DRIVER("8322", "Car, taxi and van drivers"),
    FACTORY_WORKER("9329", "Manufacturing labourers"),
    TAILOR("7531", "Tailors, dressmakers, furriers and hatters"),
    COOK("5120", "Cooks"),
    HAIRDRESSER("5141", "Hairdressers"),
    SECURITY_GUARD("5414", "Security guards"),
    DOMESTIC_WORKER("9111", "Domestic cleaners and helpers"),
    FARM_WORKER("9211", "Crop farm labourers"),
    FISHER("6222", "Inland and coastal waters fishery workers"),
    OTHER(null, null);

    private final String isco08;
    private final String occupation;

    SkillCode(String isco08, String occupation) {
        this.isco08 = isco08;
        this.occupation = occupation;
    }

    public String isco08() {
        return isco08;
    }

    public String occupation() {
        return occupation;
    }
}
