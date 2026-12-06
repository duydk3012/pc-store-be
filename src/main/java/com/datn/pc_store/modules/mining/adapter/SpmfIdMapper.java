package com.datn.pc_store.modules.mining.adapter;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Ánh xạ 2 chiều an toàn giữa ID BIGINT (Long) trong MySQL và ID số nguyên dương (int 1..N)
 * theo yêu cầu đầu vào của các thuật toán SPMF (FP-Growth, PrefixSpan).
 */
public class SpmfIdMapper {

    private final Map<Long, Integer> dbToSpmf = new HashMap<>();
    private final Map<Integer, Long> spmfToDb = new HashMap<>();
    private int nextId = 1;

    public int toSpmfId(Long dbId) {
        if (dbId == null) {
            throw new IllegalArgumentException("dbId không được null");
        }
        return dbToSpmf.computeIfAbsent(dbId, key -> {
            int assigned = nextId++;
            spmfToDb.put(assigned, key);
            return assigned;
        });
    }

    public Long toDbId(int spmfId) {
        Long dbId = spmfToDb.get(spmfId);
        if (dbId == null) {
            throw new IllegalArgumentException("Không tìm thấy ánh xạ cho spmfId=" + spmfId);
        }
        return dbId;
    }

    public List<Integer> mapAndSortAscending(Collection<Long> dbIds) {
        List<Integer> mapped = new ArrayList<>(dbIds.size());
        for (Long id : dbIds) {
            if (id != null) {
                int spmfId = toSpmfId(id);
                if (!mapped.contains(spmfId)) {
                    mapped.add(spmfId);
                }
            }
        }
        Collections.sort(mapped);
        return mapped;
    }

    public List<Long> reverseAll(int[] spmfIds) {
        List<Long> result = new ArrayList<>(spmfIds.length);
        for (int sid : spmfIds) {
            result.add(toDbId(sid));
        }
        return result;
    }

    public List<Long> reverseAll(List<Integer> spmfIds) {
        List<Long> result = new ArrayList<>(spmfIds.size());
        for (Integer sid : spmfIds) {
            result.add(toDbId(sid));
        }
        return result;
    }

    public int size() {
        return dbToSpmf.size();
    }
}
