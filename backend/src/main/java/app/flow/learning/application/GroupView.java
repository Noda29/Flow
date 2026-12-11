package app.flow.learning.application;

import app.flow.learning.domain.StudyGroup;

public record GroupView(Long id, String code, Long curatorId) {

    public static GroupView of(StudyGroup group) {
        return new GroupView(group.getId(), group.getCode(), group.getCuratorId());
    }
}
