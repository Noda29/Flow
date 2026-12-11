package app.flow.identity.application;

/**
 * Port: identity needs to know whether a study group exists, but groups are owned by the learning module. Learning
 * implements this interface (dependency inversion), so the module dependency stays one-way: learning → identity.
 */
public interface StudyGroupDirectory {

    boolean exists(Long groupId);
}
