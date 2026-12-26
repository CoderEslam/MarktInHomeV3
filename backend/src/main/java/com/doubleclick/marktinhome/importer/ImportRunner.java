package com.doubleclick.marktinhome.importer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * {@code java -jar backend.jar --spring.profiles.active=dev,import --import.file=<path>}: imports the file, logs a
 * summary, writes every skip to {@code import-report.txt} in the working directory, then exits the JVM with 0, or
 * with 1 when the file can't be read or parsed.
 */
@Component
@Profile("import")
public class ImportRunner implements ApplicationRunner {

    static final String REPORT_FILE = "import-report.txt";
    private static final Logger log = LoggerFactory.getLogger(ImportRunner.class);

    private final FirebaseImporter importer;
    private final ApplicationContext context;

    public ImportRunner(FirebaseImporter importer, ApplicationContext context) {
        this.importer = importer;
        this.context = context;
    }

    @Override
    public void run(ApplicationArguments args) {
        Environment env = context.getEnvironment();
        String file = env.getProperty("import.file", "");
        int code;
        if (file.isBlank()) {
            log.error("No import file given. Pass --import.file=<path to the Firebase export JSON>.");
            code = 1;
        } else {
            code = importFile(Path.of(file), Path.of("").toAbsolutePath());
        }
        System.exit(SpringApplication.exit(context, () -> code));
    }

    /**
     * Imports {@code file} and writes the skip list to {@code reportDir}; returns the process exit code. A failure
     * outside any record (the database going away, say) stops the import: what was done until then is still
     * logged and written, with a last line saying why it stopped, and the exit code is 1.
     */
    public int importFile(Path file, Path reportDir) {
        ImportReport report = new ImportReport();
        String stopped = null;
        try {
            log.info("Importing {}", file.toAbsolutePath());
            importer.run(file, report);
        } catch (IOException e) {
            log.error("Could not read the import file {}: {}", file.toAbsolutePath(),
                    e instanceof NoSuchFileException ? "the file doesn't exist." : e.getMessage());
            return 1;
        } catch (RuntimeException e) {
            stopped = ImportSteps.reason(e);
            log.error("The import stopped before the end: {}. Steps that finished are kept; fix the cause and run it "
                    + "again.", stopped, e);
        }
        report.imported().forEach((table, n) -> log.info("Imported {}: {}", table, n));
        log.info("Skipped {} records", report.skipped().size());
        report.skipsByReason().forEach((reason, n) -> log.info("Skipped {} x {}", n, reason));
        Path out = reportDir.resolve(REPORT_FILE);
        List<String> lines = new ArrayList<>(report.skipped().stream().map(s -> s.path() + "\t" + s.reason()).toList());
        if (stopped != null) {
            lines.add("(import stopped)\t" + stopped);
        }
        try {
            Files.write(out, lines, StandardCharsets.UTF_8);
        } catch (IOException e) {
            log.error("Could not write the import report {}: {}", out, e.getMessage());
            return 1;
        }
        log.info("Wrote every skip to {}", out);
        return stopped == null ? 0 : 1;
    }
}
