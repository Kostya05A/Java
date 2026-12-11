package com.example.repair_shop.application;

import java.nio.file.Path;

public interface WorkloadReportExporter {

    Path export(WorkloadReport report);
}
