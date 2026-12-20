package ru.unlegit.povtassocialnetwork.support;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PagedModel;
import java.util.*;
import java.util.function.Function;

public interface ResponseReader {
    <T> T one(Class<T> type, long id, long viewer);
    <T> PagedModel<T> page(Class<T> type, Query query, Pageable page);
    <T> PagedModel<T> expand(Class<T> type, Page<T> page, Function<T, Long> key, long viewer);
    // All SQL fragments are application constants. Client values are bound separately.
    final class Query {
        public String select() { return select; }
        public String order() { return order; }
        public String source() { return source.toString(); }
        public Map<String, Object> params() { return new HashMap<>(params); }

        private final String select;
        private final StringBuilder source;
        private final Map<String, Object> params = new HashMap<>();
        private final String tie;
        private String order;

        public Query(long viewer, String select, String source, String tie, String defaults) {
            params.put("viewer", viewer);
            this.select = select;
            this.source = new StringBuilder("from ").append(source);
            this.tie = tie;
            order = defaults + ", " + tie;
        }

        public Query bind(String key, Object value) {
            params.put(key, value);
            return this;
        }

        public Query where(String predicate) {
            source.append(" and (").append(predicate).append(")");
            return this;
        }

        public Query filter(String predicate, Object value) {
            if (value != null) {
                String key = "filter" + params.size();
                params.put(key, value instanceof Enum<?> e ? e.name() :
                        value instanceof java.time.Instant time ? java.sql.Timestamp.from(time) : value);
                where(predicate.replace("?", ":" + key));
            }
            return this;
        }

        public Query search(String expression, String term) {
            if (term == null || term.isBlank()) return this;
            String pattern = term.strip().replace("!", "!!").replace("%", "!%").replace("_", "!_");
            return filter("(" + expression + ") ilike ? escape '!'", "%" + pattern + "%");
        }

        public Query sort(String sort, Map<String, String> fields) {
            if (sort == null) return this;
            String[] parts = sort.split(",", -1);
            String field = fields.get(parts[0]);
            if (field == null || parts.length > 2 || parts.length == 2 && !parts[1].matches("(?i)asc|desc")) {
                throw new IllegalArgumentException("Unsupported sort");
            }
            order = field + (parts.length == 2 && parts[1].equalsIgnoreCase("desc") ? " desc" : " asc") + ", " + tie;
            return this;
        }
    }
}
