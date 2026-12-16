package dev.awakened.server.system.skills;

/** Ausloeser ohne Client-Mod. Jeder gehoert zu einem Platz. */
public enum SkillKey {
    F(1, "Schleichen + F", "F"),
    Q(2, "Schleichen + Werfen (Q)", "Q"),
    R(3, "Schleichen + Rechtsklick mit Waffe", "Rechtsklick"),
    S(4, "Doppelsprung", "Sprung"),
    L(5, "Schleichen + Linksklick in die Luft", "Linksklick");

    public final int slot;
    public final String text, brief;

    SkillKey(int slot, String text, String brief) {
        this.slot = slot;
        this.text = text;
        this.brief = brief;
    }

    public static SkillKey slot(int n) { return values()[n - 1]; }
}
