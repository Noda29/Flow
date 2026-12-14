package app.flow.learning.domain;

import java.lang.reflect.Field;

/** Simulates entities loaded from the database: in production the id is assigned by PostgreSQL. */
final class TestIds {

    private TestIds() {}

    /** Also works for subtypes (e.g. {@code Lecture}), whose {@code id} is declared in the abstract base class. */
    static <T> T withId(T entity, long id) {
        for (Class<?> type = entity.getClass(); type != null; type = type.getSuperclass()) {
            try {
                Field field = type.getDeclaredField("id");
                field.setAccessible(true);
                field.set(entity, id);
                return entity;
            } catch (NoSuchFieldException e) {
                // declared higher up the hierarchy
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("Cannot set id on " + entity.getClass(), e);
            }
        }
        throw new IllegalStateException("No id field in " + entity.getClass());
    }
}
