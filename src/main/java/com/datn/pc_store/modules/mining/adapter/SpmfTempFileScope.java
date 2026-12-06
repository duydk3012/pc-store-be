package com.datn.pc_store.modules.mining.adapter;

import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Quản lý vòng đời các file tạm phục vụ SPMF theo chuẩn AutoCloseable (try-with-resources),
 * đảm bảo xóa sạch file tạm ngay khi kết thúc hoặc xảy ra ngoại lệ.
 */
@Slf4j
public class SpmfTempFileScope implements AutoCloseable {

    private final List<Path> trackedFiles = new ArrayList<>();

    public Path createTempFile(String prefix, String suffix) throws IOException {
        Path path = Files.createTempFile(prefix, suffix);
        trackedFiles.add(path);
        return path;
    }

    public Path writeLines(String prefix, List<String> lines) throws IOException {
        Path path = createTempFile(prefix, ".txt");
        Files.write(path, lines, StandardCharsets.UTF_8);
        return path;
    }

    public List<Path> getTrackedFiles() {
        return List.copyOf(trackedFiles);
    }

    @Override
    public void close() {
        for (Path p : trackedFiles) {
            try {
                Files.deleteIfExists(p);
            } catch (IOException e) {
                log.warn("Không thể xóa file tạm SPMF {}: {}", p, e.getMessage());
            }
        }
    }
}
