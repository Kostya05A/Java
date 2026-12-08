package com.example.repair.adapter.out.csv;

import java.nio.file.Path;

// Publishes a fully written temporary file at the target path.
public interface ReportPublisher {

    void publish(Path temporaryFile, Path targetFile);
}
