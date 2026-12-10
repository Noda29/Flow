package app.flow.learning.application;

import app.flow.learning.domain.Subject;

public record SubjectView(Long id, String name) {

    public static SubjectView of(Subject subject) {
        return new SubjectView(subject.getId(), subject.getName());
    }
}
