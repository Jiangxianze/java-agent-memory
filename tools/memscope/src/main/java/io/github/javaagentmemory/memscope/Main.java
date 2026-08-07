package io.github.javaagentmemory.memscope;

import picocli.CommandLine;

public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        System.exit(new CommandLine(new MemScopeCommand()).execute(args));
    }
}
