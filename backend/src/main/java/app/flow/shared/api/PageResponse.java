package app.flow.shared.api;

import app.flow.shared.application.PageResult;
import java.util.List;
import java.util.function.Function;

/** JSON shape of every paginated list: {@code items}, {@code page} (from 0), {@code size}, {@code total}. */
public record PageResponse<T>(List<T> items, int page, int size, long total) {

    public static <V, T> PageResponse<T> from(PageResult<V> result, Function<? super V, ? extends T> mapper) {
        PageResult<T> mapped = result.map(mapper);
        return new PageResponse<>(mapped.items(), mapped.page(), mapped.size(), mapped.total());
    }
}
