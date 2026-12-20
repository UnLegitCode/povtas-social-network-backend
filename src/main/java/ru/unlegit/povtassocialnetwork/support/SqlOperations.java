package ru.unlegit.povtassocialnetwork.support;

import java.util.List;
import java.util.Map;

public interface SqlOperations {
    int change(String sql, Object... args);
    <T> T scalar(Class<T> type, String sql, Object... args);
    long id(String sql, Object... args);
    List<Map<String, Object>> rows(String sql, Object... args);
    Map<String, Object> row(String sql, Object... args);
}
