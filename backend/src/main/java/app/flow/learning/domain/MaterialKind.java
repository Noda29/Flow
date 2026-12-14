package app.flow.learning.domain;

/**
 * What a course material points to. Both kinds store only a URL (there is no binary upload); the kind tells the UI
 * which icon and action to show. Values match the {@code course_materials.kind} CHECK constraint.
 */
public enum MaterialKind {
    FILE,
    LINK
}
