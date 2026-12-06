package com.datn.pc_store.modules.mining.adapter;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Tính hệ số Silhouette Score (khoảng cách Euclidean) đánh giá chất lượng phân cụm K-Means:
 * s(i) = (b(i) - a(i)) / max(a(i), b(i)) thuộc [-1.0, 1.0].
 */
public final class SilhouetteScorer {

    private SilhouetteScorer() {
    }

    public static SilhouetteResult compute(List<double[]> vectors, List<Integer> clusterAssignments) {
        int n = vectors.size();
        if (n < 2 || clusterAssignments.size() != n) {
            return new SilhouetteResult(0.0, new double[n]);
        }

        Map<Integer, List<Integer>> membersByCluster = new HashMap<>();
        for (int i = 0; i < n; i++) {
            membersByCluster.computeIfAbsent(clusterAssignments.get(i), k -> new ArrayList<>()).add(i);
        }
        if (membersByCluster.size() < 2) {
            return new SilhouetteResult(0.0, new double[n]);
        }

        double[] sampleScores = new double[n];
        double sum = 0.0;

        for (int i = 0; i < n; i++) {
            int myCluster = clusterAssignments.get(i);
            List<Integer> myMembers = membersByCluster.get(myCluster);

            if (myMembers.size() <= 1) {
                sampleScores[i] = 0.0;
                continue;
            }

            double aSum = 0.0;
            for (int j : myMembers) {
                if (j != i) {
                    aSum += euclidean(vectors.get(i), vectors.get(j));
                }
            }
            double a = aSum / (myMembers.size() - 1);

            double b = Double.POSITIVE_INFINITY;
            for (Map.Entry<Integer, List<Integer>> entry : membersByCluster.entrySet()) {
                if (entry.getKey() == myCluster || entry.getValue().isEmpty()) {
                    continue;
                }
                double distSum = 0.0;
                for (int j : entry.getValue()) {
                    distSum += euclidean(vectors.get(i), vectors.get(j));
                }
                double avgDist = distSum / entry.getValue().size();
                if (avgDist < b) {
                    b = avgDist;
                }
            }

            double denom = Math.max(a, b);
            double s = denom > 1e-12 ? (b - a) / denom : 0.0;
            sampleScores[i] = Math.round(s * 10000.0) / 10000.0;
            sum += s;
        }

        double globalScore = Math.round((sum / n) * 10000.0) / 10000.0;
        return new SilhouetteResult(globalScore, sampleScores);
    }

    private static double euclidean(double[] a, double[] b) {
        double sumSq = 0.0;
        for (int d = 0; d < a.length; d++) {
            double diff = a[d] - b[d];
            sumSq += diff * diff;
        }
        return Math.sqrt(sumSq);
    }

    public record SilhouetteResult(double globalScore, double[] sampleScores) {
    }
}
