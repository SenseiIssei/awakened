package dev.awakened.server.hell;

/** Ein Gefangener im Hoellenschlund (in Store.world gespeichert, auch offline). */
public final class Gefangener {
    public String name = "";
    /** Spielmodus vor dem Einsperren (wird beim Freilassen wiederhergestellt). */
    public String gm = "survival";
    /** Rueckkehrpunkt. */
    public String retDim;
    public double retX, retY, retZ;
    public float retYaw;
    public int deaths, bestWave;
    public long since;
}
