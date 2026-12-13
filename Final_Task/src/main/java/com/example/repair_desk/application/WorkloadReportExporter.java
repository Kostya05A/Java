package com.example.repair_desk.application;

import java.nio.file.Path;

public interface WorkloadReportExporter {

    Path export(WorkloadReport report);
}
