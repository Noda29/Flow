package app.flow.learning.infra;

import app.flow.identity.application.StudyGroupDirectory;
import app.flow.learning.domain.StudyGroupRepository;
import org.springframework.stereotype.Component;

/** Answers identity's question "does this group exist?" from learning's own repository. */
@Component
class StudyGroupDirectoryAdapter implements StudyGroupDirectory {

    private final StudyGroupRepository groups;

    StudyGroupDirectoryAdapter(StudyGroupRepository groups) {
        this.groups = groups;
    }

    @Override
    public boolean exists(Long groupId) {
        return groupId != null && groups.existsById(groupId);
    }
}
