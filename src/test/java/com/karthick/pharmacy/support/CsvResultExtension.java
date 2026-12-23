package com.karthick.pharmacy.support;

import org.junit.jupiter.api.extension.BeforeTestExecutionCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.TestWatcher;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

/** JUnit extension: writes one row per test to results/test_results.csv (used by the Power BI QA dashboard). */
public class CsvResultExtension implements BeforeTestExecutionCallback, TestWatcher {

    private static final Path FILE = Path.of("results", "test_results.csv");
    private static final String HEADER = "run_id,run_date,test_type,test_class,test_name,description,status,duration_ms,error_message\n";
    private static final String RUN_ID = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
    private static final ExtensionContext.Namespace NS = ExtensionContext.Namespace.create(CsvResultExtension.class);

    @Override
    public void beforeTestExecution(ExtensionContext context) {
        context.getStore(NS).put("start", System.currentTimeMillis());
    }

    @Override
    public void testSuccessful(ExtensionContext context) {
        write(context, "PASS", "");
    }

    @Override
    public void testFailed(ExtensionContext context, Throwable cause) {
        write(context, "FAIL", cause == null ? "" : String.valueOf(cause.getMessage()));
    }

    @Override
    public void testAborted(ExtensionContext context, Throwable cause) {
        write(context, "SKIP", cause == null ? "" : String.valueOf(cause.getMessage()));
    }

    @Override
    public void testDisabled(ExtensionContext context, Optional<String> reason) {
        write(context, "SKIP", reason.orElse(""));
    }

    private static synchronized void write(ExtensionContext context, String status, String error) {
        Long start = context.getStore(NS).get("start", Long.class);
        long duration = start == null ? 0 : System.currentTimeMillis() - start;
        String className = context.getRequiredTestClass().getSimpleName();
        String type = className.endsWith("UiTest") ? "UI" : "Service";
        String line = String.join(",",
                RUN_ID,
                LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")),
                type,
                className,
                context.getRequiredTestMethod().getName(),
                esc(context.getDisplayName()),
                status,
                String.valueOf(duration),
                esc(error)) + "\n";
        try {
            Files.createDirectories(FILE.getParent());
            if (!Files.exists(FILE)) {
                Files.writeString(FILE, HEADER, StandardOpenOption.CREATE);
            }
            Files.writeString(FILE, line, StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String esc(String s) {
        String v = s == null ? "" : s.replace("\"", "\"\"").replace("\n", " ").replace("\r", " ");
        return "\"" + v + "\"";
    }
}
