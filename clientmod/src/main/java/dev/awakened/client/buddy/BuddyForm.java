package dev.awakened.client.buddy;

/** Am AvatarRenderState: welche Begleiterin (-1 = keine) und welches Wesen (fuer den Bewegungszustand). */
public interface BuddyForm {
    int fk$buddy();
    void fk$buddy(int style);
    int fk$id();
    void fk$id(int id);
}
