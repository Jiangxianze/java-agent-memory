package io.github.javaagentmemory.memscope;

import java.util.List;

public interface MemoryAdapter extends AutoCloseable {

    String name();

    String add(Scenario.Scope scope, Scenario.MemoryInput memory) throws Exception;

    void delete(Scenario.Scope scope, String handle) throws Exception;

    List<String> search(Scenario.Scope scope, String query, int topK) throws Exception;

    @Override
    default void close() throws Exception {
    }
}
