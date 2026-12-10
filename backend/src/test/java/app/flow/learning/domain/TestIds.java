package app.flow.learning.domain;

import java.lang.reflect.Field;

/** Simulates entities loaded from the database: in production the id is assigned by PostgreSQL. */
final class TestIds {

    private TestIds() {}

    static <T> T withId(T entity, long id) {
        try {
            Field field = entity.getClass().getDeclaredField("id");
            field.setAccessible(true);
            field.set(entity, id);
            return entity;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot set id on " + entity.getClass(), e);
        }
    }
}
