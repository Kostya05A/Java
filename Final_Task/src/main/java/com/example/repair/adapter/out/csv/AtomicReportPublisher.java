package com.example.repair.adapter.out.csv;

import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

// Publishes a report by atomically replacing the target file.
@Component
public class AtomicReportPublisher implements ReportPublisher {

    @Override
    public void publish(Path temporaryFile, Path targetFile) {
        try {
            Files.move(
                    temporaryFile,
                    targetFile,
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException exception) {
            throw new ReportExportException(
                    "The report directory does not support atomic file moves", exception);
        } catch (IOException exception) {
            throw new ReportExportException("Could not publish the workload report", exception);
        }
    }
}
