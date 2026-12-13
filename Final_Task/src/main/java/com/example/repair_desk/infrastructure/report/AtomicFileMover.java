package com.example.repair_desk.infrastructure.report;

import java.io.IOException;
import java.nio.file.Path;

public interface AtomicFileMover {

    void move(Path source, Path target) throws IOException;
}
