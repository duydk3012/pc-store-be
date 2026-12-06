package com.datn.pc_store.modules.mining.adapter;

import java.util.ArrayList;
import java.util.List;

/**
 * Chuẩn hóa Z-Score cho ma trận đặc trưng đa chiều trước khi đưa vào SPMF AlgoKMeans.
 * Xử lý an toàn trường hợp độ lệch chuẩn bằng 0 (trả về 0.0, không sinh NaN/Infinity).
 */
public final class ZScoreNormalizer {

    private ZScoreNormalizer() {
    }

    public static NormalizationResult normalize(List<double[]> rawVectors) {
        if (rawVectors == null || rawVectors.isEmpty()) {
            return new NormalizationResult(List.of(), new double[0], new double[0]);
        }
        int dims = rawVectors.get(0).length;
        int n = rawVectors.size();
        double[] means = new double[dims];
        double[] stds = new double[dims];

        for (double[] vec : rawVectors) {
            for (int d = 0; d < dims; d++) {
                means[d] += vec[d];
            }
        }
        for (int d = 0; d < dims; d++) {
            means[d] /= n;
        }

        for (double[] vec : rawVectors) {
            for (int d = 0; d < dims; d++) {
                double diff = vec[d] - means[d];
                stds[d] += diff * diff;
            }
        }
        for (int d = 0; d < dims; d++) {
            stds[d] = Math.sqrt(stds[d] / n);
        }

        List<double[]> normalized = new ArrayList<>(n);
        for (double[] vec : rawVectors) {
            double[] z = new double[dims];
            for (int d = 0; d < dims; d++) {
                z[d] = stds[d] > 1e-12 ? (vec[d] - means[d]) / stds[d] : 0.0;
            }
            normalized.add(z);
        }
        return new NormalizationResult(normalized, means, stds);
    }

    public record NormalizationResult(List<double[]> normalizedVectors, double[] means, double[] stds) {
    }
}
