package app.flow.learning.application;

import app.flow.learning.domain.MaterialKind;

/** {@code lessonId} is optional: {@code null} attaches the material to the whole course. */
public record CreateMaterialCommand(String title, MaterialKind kind, String url, Long lessonId) {}
