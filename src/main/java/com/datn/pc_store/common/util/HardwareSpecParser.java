package com.datn.pc_store.common.util;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.text.Normalizer;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Bộ phân tích thông số kỹ thuật đa định dạng dùng chung cho cả {@code modules.mining} và {@code modules.recommendation}:
 * <ul>
 *     <li>Định dạng 1: Văn bản bán cấu trúc tiếng Việt dạng {@code Key: Value; Key2: Value2} (catalog NguyenCongPC trong V2).</li>
 *     <li>Định dạng 2: Chuỗi JSON {@code {...}} (API quản trị hoặc dữ liệu kiểm thử).</li>
 * </ul>
 */
public final class HardwareSpecParser {

    private static final Pattern DIACRITICS = Pattern.compile("\\p{InCombiningDiacriticalMarks}+");
    private static final Pattern SEGMENT_SPLIT = Pattern.compile("[;\\r\\n]+");
    private static final Pattern LIST_SPLIT = Pattern.compile("[,/|&]+");
    private static final Pattern WATT_PATTERN = Pattern.compile("(\\d{3,4})\\s*W\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern HZ_PATTERN = Pattern.compile("(\\d{2,3})\\s*HZ\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern CAPACITY_PATTERN = Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*(TB|GB)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern FIRST_INT_PATTERN = Pattern.compile("(\\d+)");
    private static final Pattern STANDALONE_ATX_PATTERN = Pattern.compile("(?<![A-Z0-9-])ATX(?![A-Z0-9-])");
    private static final Pattern SOCKET_FROM_NAME_PATTERN = Pattern.compile(
            "(?:SOCKET\\s*)?(AM5|AM4|STR5|LGA\\s*1851|LGA\\s*1700|LGA\\s*1200|LGA\\s*115\\d|LGA\\s*3647)",
            Pattern.CASE_INSENSITIVE
    );

    private HardwareSpecParser() {
    }

    public static ParsedSpec parse(String rawSpec, String productName, ObjectMapper objectMapper) {
        Map<String, String> rawAttributes = new LinkedHashMap<>();
        Double ratingAvg = null;
        Integer ratingCount = null;

        if (rawSpec != null && !rawSpec.isBlank()) {
            String trimmed = rawSpec.trim();
            if (trimmed.startsWith("{") && objectMapper != null) {
                try {
                    Map<String, Object> jsonMap = objectMapper.readValue(trimmed, new TypeReference<>() {});
                    for (Map.Entry<String, Object> e : jsonMap.entrySet()) {
                        if (e.getValue() == null) continue;
                        String k = e.getKey().trim();
                        if ("rating_avg".equalsIgnoreCase(k) && e.getValue() instanceof Number n) {
                            ratingAvg = n.doubleValue();
                        } else if ("rating_count".equalsIgnoreCase(k) && e.getValue() instanceof Number n) {
                            ratingCount = n.intValue();
                        } else {
                            String v = String.valueOf(e.getValue()).trim();
                            if (!v.isEmpty() && !"null".equalsIgnoreCase(v) && !"none".equalsIgnoreCase(v)) {
                                rawAttributes.put(k, v);
                            }
                        }
                    }
                } catch (Exception ignored) {
                    parseKeyValueSegments(trimmed, rawAttributes);
                }
            } else {
                parseKeyValueSegments(trimmed, rawAttributes);
            }
        }

        // Index các key đã bỏ dấu & chữ thường để tra cứu linh hoạt tiếng Việt lẫn tiếng Anh
        Map<String, String> normalizedMap = new LinkedHashMap<>();
        for (Map.Entry<String, String> e : rawAttributes.entrySet()) {
            normalizedMap.putIfAbsent(normalizeKey(e.getKey()), e.getValue());
        }

        String categoryTypeHint = firstNonBlank(normalizedMap, "category_type");
        if (ratingAvg == null) {
            ratingAvg = parseDoubleOrNull(firstNonBlank(normalizedMap, "rating_avg"));
        }
        if (ratingCount == null) {
            ratingCount = parseFirstInt(firstNonBlank(normalizedMap, "rating_count"));
        }

        // 1. Socket đơn của CPU / Mainboard (tránh nhầm "Socket hỗ trợ (Socket Compatibility)" của Tản nhiệt)
        String socketRaw = firstNonBlank(normalizedMap, "socket", "socket ho tro");
        String socket = normalizeSingleSocket(socketRaw);
        if (socket == null && productName != null) {
            socket = extractSocketFromName(productName);
        }

        // 2. Tập socket hỗ trợ của Tản nhiệt
        String coolerSocketRaw = firstNonBlank(normalizedMap,
                "cooler_sockets",
                "socket ho tro (socket compatibility)",
                "socket compatibility");
        Set<String> coolerSupportedSockets = parseCoolerSockets(coolerSocketRaw, productName);

        // 3. Chuẩn RAM & Form Factor RAM (U-DIMM / SO-DIMM / R-DIMM)
        String ramTypeRaw = firstNonBlank(normalizedMap,
                "ram_type",
                "chuan ram ho tro",
                "chuan ram (memory type)",
                "ram");
        String ramType = normalizeRamType(ramTypeRaw);
        if (ramType == null && productName != null) {
            ramType = normalizeRamType(productName);
        }

        String ramFormRaw = firstNonBlank(normalizedMap,
                "ram_form_factor",
                "loai ram (form factor)",
                "ram");
        String ramFormFactor = normalizeRamFormFactor(ramFormRaw);
        if (ramFormFactor == null && productName != null) {
            ramFormFactor = normalizeRamFormFactor(productName);
        }

        // 4. Form factor Mainboard & danh sách kích thước Case hỗ trợ
        String boardFormRaw = firstNonBlank(normalizedMap,
                "form_factor",
                "kich thuoc (form factor)");
        String boardFormFactor = normalizeSingleBoardFormFactor(boardFormRaw);

        String caseSupportRaw = firstNonBlank(normalizedMap,
                "supported_form_factors",
                "case_form_factors",
                "mainboard ho tro");
        Set<String> caseSupportedBoardFormFactors = parseCaseSupportedFormFactors(caseSupportRaw);

        // 5. Công suất nguồn PSU & nguồn đề xuất GPU
        String psuWattRaw = firstNonBlank(normalizedMap,
                "wattage",
                "cong suat toi da (wattage)",
                "nguon");
        Integer psuWattage = parseWattage(psuWattRaw);

        String recPsuRaw = firstNonBlank(normalizedMap,
                "recommended_psu_w",
                "nguon de xuat (recommended psu)");
        Integer recommendedPsuWattage = parseWattage(recPsuRaw);

        // 6. Chỉ số hiệu năng & đặc trưng nội dung
        String coresRaw = firstNonBlank(normalizedMap, "cores", "tong so nhan (cores)", "so nhan / so luong", "so nhan/ so luong");
        Integer cores = parseFirstInt(coresRaw);
        if (cores == null) {
            cores = extractCoresFromCpuLine(firstNonBlank(normalizedMap, "cpu"));
        }

        String ramRawKey = firstNonBlank(normalizedMap, "ram_gb", "tong dung luong (total capacity)", "ram");
        Integer ramGb = parseCapacityGb(ramRawKey);
        if (ramGb == null && ramType != null) {
            ramGb = parseCapacityGb(firstNonBlank(normalizedMap, "capacity_gb"));
        }
        if (ramGb != null && ramGb > 512) {
            ramGb = null; // Tránh nhầm thông số SSD lớn nếu rơi vào fallback
        }

        String vramRaw = firstNonBlank(normalizedMap, "vram_gb", "dung luong vram");
        Integer vramGb = parseCapacityGb(vramRaw);
        if (vramGb == null) {
            String vgaLine = firstNonBlank(normalizedMap, "vga", "card man hinh", "card do hoa");
            if (vgaLine != null) {
                vramGb = parseCapacityGb(vgaLine);
            }
        }

        String storageRaw = firstNonBlank(normalizedMap, "storage_gb", "capacity_gb", "dung luong (capacity)", "o cung", "ssd");
        Integer storageGb = parseCapacityGb(storageRaw);

        String hzRaw = firstNonBlank(normalizedMap, "refresh_rate_hz", "tan so quet (refresh rate)", "man hinh");
        Integer refreshRateHz = parseMaxHz(hzRaw);

        String chipset = firstNonBlank(normalizedMap, "chipset");
        String gpuVendor = firstNonBlank(normalizedMap, "gpu_brand", "nha san xuat chip (gpu vendor)");
        String gpuSeriesOrModel = firstNonBlank(normalizedMap, "ma gpu (gpu model)", "dong gpu (gpu series)", "vga", "card man hinh", "card do hoa");
        String panelType = normalizePanelType(firstNonBlank(normalizedMap, "panel_type", "tam nen hien thi (panel type)", "man hinh"));
        String coolerType = firstNonBlank(normalizedMap, "cooler_type", "loai tan nhiet (cooler type)");
        String efficiency = firstNonBlank(normalizedMap, "efficiency", "chung nhan hieu suat (80 plus)");
        String segment = firstNonBlank(normalizedMap, "segment");
        String cpuLine = firstNonBlank(normalizedMap, "cpu_brand", "dong cpu (series)", "cpu");
        String cpuBrand = detectCpuBrand(cpuLine);
        String cpuTier = firstNonBlank(normalizedMap, "cpu_tier", "dong cpu (series)");
        String interfaceType = firstNonBlank(normalizedMap, "interface", "chuan giao tiep (interface)");
        String switches = firstNonBlank(normalizedMap, "switches", "switch");
        String connectionType = firstNonBlank(normalizedMap, "connection_type", "ket noi", "kieu ket noi", "dang ket noi", "chuan ket noi");
        String os = firstNonBlank(normalizedMap, "os", "he dieu hanh");

        String gpuTypeVal = firstNonBlank(normalizedMap, "gpu_type");
        boolean dedicatedGpu = "dedicated".equalsIgnoreCase(gpuTypeVal)
                || vramGb != null
                || hasDedicatedGpuHint(gpuSeriesOrModel);

        return new ParsedSpec(
                Collections.unmodifiableMap(rawAttributes),
                categoryTypeHint,
                socket,
                Collections.unmodifiableSet(coolerSupportedSockets),
                ramType,
                ramFormFactor,
                boardFormFactor,
                Collections.unmodifiableSet(caseSupportedBoardFormFactors),
                psuWattage,
                recommendedPsuWattage,
                cores,
                ramGb,
                vramGb,
                storageGb,
                refreshRateHz,
                chipset,
                gpuSeriesOrModel,
                panelType,
                coolerType,
                efficiency,
                segment,
                cpuBrand,
                cpuTier,
                gpuVendor,
                interfaceType,
                switches,
                connectionType,
                os,
                dedicatedGpu,
                ratingAvg,
                ratingCount
        );
    }

    /**
     * Tính chỉ số độ cao cấp kỹ thuật (Spec Score trong khoảng 35.0..100.0) dùng cho Phân cụm K-Means & Điểm phổ biến.
     */
    public static double computeSpecScore(ParsedSpec spec) {
        if (spec == null) {
            return 40.0;
        }
        double score = 35.0;
        if (spec.cores() != null) {
            score += Math.min(24.0, Math.max(0.0, spec.cores() * 1.5));
        }
        if (spec.ramGb() != null) {
            score += Math.min(22.0, Math.max(0.0, spec.ramGb() * 0.65));
        }
        if (spec.vramGb() != null) {
            score += Math.min(28.0, Math.max(0.0, spec.vramGb() * 1.8));
        }
        if (spec.psuWattage() != null) {
            score += Math.min(25.0, Math.max(0.0, spec.psuWattage() * 0.025));
        }
        if (spec.refreshRateHz() != null) {
            score += Math.min(25.0, Math.max(0.0, spec.refreshRateHz() * 0.10));
        }
        if (spec.storageGb() != null) {
            score += Math.min(18.0, Math.max(0.0, spec.storageGb() * 0.008));
        }
        if (spec.dedicatedGpu()) {
            score += 15.0;
        }
        if (spec.ramType() != null && spec.ramType().toUpperCase(Locale.ROOT).contains("DDR5")) {
            score += 10.0;
        }
        if ("AM5".equals(spec.socket()) || "LGA1851".equals(spec.socket()) || "STR5".equals(spec.socket())) {
            score += 8.0;
        }
        if (spec.coolerType() != null) {
            String ct = spec.coolerType().toUpperCase(Locale.ROOT);
            if (ct.contains("AIO") && (ct.contains("360") || ct.contains("280") || ct.contains("420"))) {
                score += 8.0;
            }
        }
        if (spec.efficiency() != null) {
            String eff = spec.efficiency().toUpperCase(Locale.ROOT);
            if (eff.contains("TITANIUM") || eff.contains("PLATINUM") || eff.contains("GOLD")) {
                score += 8.0;
            }
        }
        if (spec.ratingAvg() != null && spec.ratingAvg() > 0) {
            score += spec.ratingAvg() * 3.0;
        }
        return Math.min(100.0, Math.round(score * 100.0) / 100.0);
    }

    private static void parseKeyValueSegments(String text, Map<String, String> out) {
        String[] segments = SEGMENT_SPLIT.split(text);
        for (String seg : segments) {
            int colonIdx = seg.indexOf(':');
            if (colonIdx <= 0) continue;
            String key = seg.substring(0, colonIdx).trim();
            String val = seg.substring(colonIdx + 1).trim();
            if (!key.isEmpty() && !val.isEmpty() && !"Chi tiết".equalsIgnoreCase(val) && !"N/A".equalsIgnoreCase(val)) {
                out.putIfAbsent(key, val);
            }
        }
    }

    private static String normalizeKey(String raw) {
        String noDiacritics = stripDiacritics(raw).toLowerCase(Locale.ROOT).trim();
        return noDiacritics.replaceAll("\\s+", " ");
    }

    public static String stripDiacritics(String input) {
        if (input == null) return "";
        String replaced = input.replace('đ', 'd').replace('Đ', 'D');
        String normalized = Normalizer.normalize(replaced, Normalizer.Form.NFD);
        return DIACRITICS.matcher(normalized).replaceAll("");
    }

    private static String firstNonBlank(Map<String, String> normalizedMap, String... candidateKeys) {
        for (String key : candidateKeys) {
            String val = normalizedMap.get(key);
            if (val != null && !val.isBlank()) {
                return val.trim();
            }
        }
        return null;
    }

    private static String normalizeSingleSocket(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String upper = stripDiacritics(raw).toUpperCase(Locale.ROOT);
        if (upper.contains("AM5")) return "AM5";
        if (upper.contains("AM4")) return "AM4";
        if (upper.contains("STR5") || upper.contains("TR5")) return "STR5";
        if (upper.contains("TR4")) return "TR4";
        if (upper.contains("1851")) return "LGA1851";
        if (upper.contains("1700")) return "LGA1700";
        if (upper.contains("1200")) return "LGA1200";
        if (upper.contains("115")) return "LGA115X";
        if (upper.contains("3647")) return "LGA3647";
        return null;
    }

    private static String extractSocketFromName(String name) {
        Matcher m = SOCKET_FROM_NAME_PATTERN.matcher(name);
        if (m.find()) {
            return normalizeSingleSocket(m.group(1));
        }
        return null;
    }

    private static Set<String> parseCoolerSockets(String raw, String productName) {
        Set<String> sockets = new LinkedHashSet<>();
        if (raw != null && !raw.isBlank()) {
            String upper = stripDiacritics(raw).toUpperCase(Locale.ROOT);
            if (upper.contains("1700")) sockets.add("LGA1700");
            if (upper.contains("1851")) sockets.add("LGA1851");
            if (upper.contains("1200")) sockets.add("LGA1200");
            if (upper.contains("115")) sockets.add("LGA115X");
            if (upper.contains("AM5")) sockets.add("AM5");
            if (upper.contains("AM4")) sockets.add("AM4");
            if (upper.contains("STR5") || upper.contains("TR5")) sockets.add("STR5");
            if (upper.contains("TR4")) sockets.add("TR4");
            if (upper.contains("3647")) sockets.add("LGA3647");
        }
        if (productName != null && productName.toUpperCase(Locale.ROOT).contains("3647")) {
            sockets.add("LGA3647");
        }
        return sockets;
    }

    private static String normalizeRamType(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String upper = raw.toUpperCase(Locale.ROOT);
        boolean ddr5 = upper.contains("DDR5");
        boolean ddr4 = upper.contains("DDR4");
        boolean ddr3 = upper.contains("DDR3");
        if (ddr5 && ddr4) return "DDR4/DDR5";
        if (ddr5) return "DDR5";
        if (ddr4) return "DDR4";
        if (ddr3) return "DDR3";
        return null;
    }

    private static String normalizeRamFormFactor(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String upper = raw.toUpperCase(Locale.ROOT);
        if (upper.contains("SO-DIMM") || upper.contains("SODIMM")) return "SODIMM";
        if (upper.contains("U-DIMM") || upper.contains("UDIMM")) return "UDIMM";
        if (upper.contains("R-DIMM") || upper.contains("RDIMM") || upper.contains("ECC REG")) return "RDIMM";
        return null;
    }

    private static String normalizeSingleBoardFormFactor(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String upper = stripDiacritics(raw).toUpperCase(Locale.ROOT);
        if (upper.contains("E-ATX") || upper.contains("EATX")) return "EATX";
        if (upper.contains("MICRO-ATX") || upper.contains("MICRO ATX") || upper.contains("MATX")) return "MATX";
        if (upper.contains("MINI-ITX") || upper.contains("MINI ITX") || upper.contains("ITX")) return "ITX";
        if (STANDALONE_ATX_PATTERN.matcher(upper).find()) return "ATX";
        return null;
    }

    private static Set<String> parseCaseSupportedFormFactors(String raw) {
        if (raw == null || raw.isBlank()) return Set.of();
        String upper = stripDiacritics(raw).toUpperCase(Locale.ROOT);
        Set<String> set = new LinkedHashSet<>();
        for (String part : LIST_SPLIT.split(upper)) {
            String tok = part.trim();
            if (tok.isEmpty()) continue;
            if (tok.contains("E-ATX") || tok.contains("EATX")) {
                set.add("EATX");
            } else if (tok.contains("MICRO-ATX") || tok.contains("MICRO ATX") || tok.contains("MATX")) {
                set.add("MATX");
            } else if (tok.contains("MINI-ITX") || tok.contains("MINI ITX") || tok.contains("ITX")) {
                set.add("ITX");
            } else if (STANDALONE_ATX_PATTERN.matcher(tok).find()) {
                set.add("ATX");
            }
        }
        // Trường hợp ghi "Hỗ trợ Mainboard giấu dây (Back-connect)" thường tương thích ATX/mATX/ITX
        if (set.isEmpty() && upper.contains("BACK-CONNECT")) {
            set.add("ATX");
            set.add("MATX");
            set.add("ITX");
        }
        return set;
    }

    private static Integer parseWattage(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String trimmed = raw.trim();
        if (trimmed.matches("^\\d{3,4}$")) {
            return Integer.parseInt(trimmed);
        }
        Matcher m = WATT_PATTERN.matcher(trimmed);
        if (m.find()) {
            return Integer.parseInt(m.group(1));
        }
        return null;
    }

    private static Integer parseMaxHz(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String trimmed = raw.trim();
        if (trimmed.matches("^\\d{2,3}$")) {
            return Integer.parseInt(trimmed);
        }
        Matcher m = HZ_PATTERN.matcher(trimmed);
        Integer maxHz = null;
        while (m.find()) {
            int val = Integer.parseInt(m.group(1));
            if (maxHz == null || val > maxHz) {
                maxHz = val;
            }
        }
        return maxHz;
    }

    private static Integer parseCapacityGb(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String trimmed = raw.trim();
        if (trimmed.matches("^\\d+$")) {
            return Integer.parseInt(trimmed);
        }
        Matcher m = CAPACITY_PATTERN.matcher(trimmed);
        if (m.find()) {
            double num = Double.parseDouble(m.group(1));
            String unit = m.group(2).toUpperCase(Locale.ROOT);
            int gb = (int) Math.round("TB".equals(unit) ? num * 1024.0 : num);
            return gb > 0 ? gb : null;
        }
        return null;
    }

    private static Integer parseFirstInt(String raw) {
        if (raw == null || raw.isBlank()) return null;
        Matcher m = FIRST_INT_PATTERN.matcher(raw.trim());
        if (m.find()) {
            try {
                return Integer.parseInt(m.group(1));
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private static Double parseDoubleOrNull(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return Double.parseDouble(raw.trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static Integer extractCoresFromCpuLine(String cpuLine) {
        if (cpuLine == null) return null;
        Matcher m = Pattern.compile("(\\d+)\\s*(?:nhân|nhan|cores?)\\b", Pattern.CASE_INSENSITIVE).matcher(cpuLine);
        if (m.find()) {
            return Integer.parseInt(m.group(1));
        }
        return null;
    }

    private static String detectCpuBrand(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String upper = raw.toUpperCase(Locale.ROOT);
        if (upper.contains("INTEL")) return "Intel";
        if (upper.contains("AMD") || upper.contains("RYZEN")) return "AMD";
        if (upper.contains("APPLE") || upper.contains("M1") || upper.contains("M2") || upper.contains("M3") || upper.contains("M4")) {
            return "Apple";
        }
        return null;
    }

    private static String normalizePanelType(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String upper = raw.toUpperCase(Locale.ROOT);
        if (upper.contains("QD-OLED") || upper.contains("WOLED") || upper.contains("OLED")) return "OLED";
        if (upper.contains("FAST IPS") || upper.contains("NANO IPS") || upper.contains("IPS")) return "IPS";
        if (upper.contains("VA")) return "VA";
        if (upper.contains("TN")) return "TN";
        return raw.length() <= 24 ? raw : null;
    }

    private static boolean hasDedicatedGpuHint(String raw) {
        if (raw == null || raw.isBlank()) return false;
        String upper = stripDiacritics(raw).toUpperCase(Locale.ROOT);
        if (upper.contains("TICH HOP") || upper.contains("INTEGRATED") || upper.contains("IRIS XE") || upper.contains("UHD GRAPHICS")) {
            return false;
        }
        return upper.contains("RTX") || upper.contains("GTX") || upper.contains("RADEON RX")
                || upper.contains("QUADRO") || upper.contains("ARC ") || upper.contains("DEDICATED");
    }

    public record ParsedSpec(
            Map<String, String> rawAttributes,
            String categoryTypeHint,
            String socket,
            Set<String> coolerSupportedSockets,
            String ramType,
            String ramFormFactor,
            String boardFormFactor,
            Set<String> caseSupportedBoardFormFactors,
            Integer psuWattage,
            Integer recommendedPsuWattage,
            Integer cores,
            Integer ramGb,
            Integer vramGb,
            Integer storageGb,
            Integer refreshRateHz,
            String chipset,
            String gpuModel,
            String panelType,
            String coolerType,
            String efficiency,
            String segment,
            String cpuBrand,
            String cpuTier,
            String gpuBrand,
            String interfaceType,
            String switches,
            String connectionType,
            String os,
            boolean dedicatedGpu,
            Double ratingAvg,
            Integer ratingCount
    ) {
    }
}
