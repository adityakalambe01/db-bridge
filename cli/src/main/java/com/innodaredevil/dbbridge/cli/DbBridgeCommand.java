package com.innodaredevil.dbbridge.cli;

import com.innodaredevil.dbbridge.engine.EngineIdentity;
import picocli.CommandLine;
import picocli.CommandLine.Command;

@Command(name = "dbbridge", description = "DB Bridge command-line client")
public class DbBridgeCommand implements Runnable {
    @Override
    public void run() {
        System.out.println(EngineIdentity.moduleName());
    }

    public static void main(String[] args) {
        new CommandLine(new DbBridgeCommand()).execute(args);
    }
}
