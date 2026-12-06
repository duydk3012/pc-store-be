-- ============================================================================
-- PC Store: Data Mining & Model Versioning Tables (SPMF Integration)
-- Supports 4 SPMF pipelines:
--   0: ASSOCIATION_RULE   (AlgoFPGrowth + AlgoAgrawalFaster94)
--   1: SEQUENTIAL_PATTERN (AlgoPrefixSpan - category & product level)
--   2: RFM_CLUSTERING     (AlgoKMeans + Z-Score + Silhouette Score)
--   3: PRODUCT_CLUSTERING (AlgoKMeans on 100% real catalog products)
-- Enforces strict separation of data_origin: 0 = REAL, 1 = DEMO_BENCHMARK
-- ============================================================================

CREATE TABLE mining_model_runs (
    id                           BIGINT            NOT NULL AUTO_INCREMENT,
    model_type                   TINYINT UNSIGNED  NOT NULL COMMENT '0: association_rule, 1: sequential_pattern, 2: rfm_clustering, 3: product_clustering',
    algorithm_name               VARCHAR(100)      NOT NULL,
    data_origin                  TINYINT UNSIGNED  NOT NULL DEFAULT 0 COMMENT '0: real, 1: demo_benchmark',
    parameters_json              TEXT              NULL,
    metrics_json                 TEXT              NULL,
    record_count                 INT               NOT NULL DEFAULT 0,
    status                       TINYINT UNSIGNED  NOT NULL DEFAULT 0 COMMENT '0: running, 1: success, 2: failed, 3: skipped_insufficient_data',
    is_active                    TINYINT UNSIGNED  NOT NULL DEFAULT 0 COMMENT '0: false, 1: true',
    note                         VARCHAR(500)      NULL,
    started_at                   DATETIME(6)       NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    finished_at                  DATETIME(6)       NULL,
    created_by                   BIGINT            NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_mmr_created_by FOREIGN KEY (created_by) REFERENCES users (id) ON DELETE SET NULL,
    CONSTRAINT chk_mmr_model_type CHECK (model_type BETWEEN 0 AND 3),
    CONSTRAINT chk_mmr_data_origin CHECK (data_origin IN (0, 1)),
    CONSTRAINT chk_mmr_status CHECK (status BETWEEN 0 AND 3),
    CONSTRAINT chk_mmr_is_active CHECK (is_active IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_mmr_type_active ON mining_model_runs (model_type, is_active);
CREATE INDEX idx_mmr_type_origin_started ON mining_model_runs (model_type, data_origin, started_at);

-- 1. Product Clustering (100% Real Catalog Segmentation via SPMF AlgoKMeans)
CREATE TABLE mining_product_clusters (
    id                           BIGINT            NOT NULL AUTO_INCREMENT,
    run_id                       BIGINT            NOT NULL,
    product_id                   BIGINT            NOT NULL,
    cluster_id                   INT               NOT NULL,
    cluster_label                VARCHAR(100)      NOT NULL,
    price_vnd                    BIGINT            NOT NULL DEFAULT 0,
    spec_score                   DOUBLE            NOT NULL DEFAULT 0,
    silhouette_sample            DOUBLE            NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT uk_mpc_run_product UNIQUE (run_id, product_id),
    CONSTRAINT fk_mpc_run FOREIGN KEY (run_id) REFERENCES mining_model_runs (id) ON DELETE CASCADE,
    CONSTRAINT fk_mpc_product FOREIGN KEY (product_id) REFERENCES products (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_mpc_run_cluster ON mining_product_clusters (run_id, cluster_id);

-- 2. Association Rules (Market Basket Analysis via SPMF AlgoFPGrowth + AlgoAgrawalFaster94)
CREATE TABLE mining_association_rules (
    id                           BIGINT            NOT NULL AUTO_INCREMENT,
    run_id                       BIGINT            NOT NULL,
    antecedent_ids_json          TEXT              NOT NULL,
    consequent_ids_json          TEXT              NOT NULL,
    support                      DOUBLE            NOT NULL,
    confidence                   DOUBLE            NOT NULL,
    lift                         DOUBLE            NOT NULL,
    occurrence_count             INT               NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT fk_mar_run FOREIGN KEY (run_id) REFERENCES mining_model_runs (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_mar_run_lift_conf ON mining_association_rules (run_id, lift, confidence);

-- 3. Sequential Patterns (Customer Upgrade Journey via SPMF AlgoPrefixSpan)
CREATE TABLE mining_sequential_patterns (
    id                           BIGINT            NOT NULL AUTO_INCREMENT,
    run_id                       BIGINT            NOT NULL,
    granularity                  TINYINT UNSIGNED  NOT NULL DEFAULT 1 COMMENT '0: product, 1: category',
    sequence_json                TEXT              NOT NULL,
    support_count                INT               NOT NULL DEFAULT 0,
    support_ratio                DOUBLE            NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT fk_msp_run FOREIGN KEY (run_id) REFERENCES mining_model_runs (id) ON DELETE CASCADE,
    CONSTRAINT chk_msp_granularity CHECK (granularity IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_msp_run_support ON mining_sequential_patterns (run_id, support_count);

-- 4. RFM Customer Clusters (Customer Segmentation via SPMF AlgoKMeans)
CREATE TABLE mining_customer_clusters (
    id                           BIGINT            NOT NULL AUTO_INCREMENT,
    run_id                       BIGINT            NOT NULL,
    user_id                      BIGINT            NOT NULL,
    cluster_id                   INT               NOT NULL,
    cluster_label                VARCHAR(100)      NOT NULL,
    recency_days                 INT               NOT NULL DEFAULT 0,
    frequency                    INT               NOT NULL DEFAULT 0,
    monetary                     BIGINT            NOT NULL DEFAULT 0,
    silhouette_sample            DOUBLE            NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT uk_mcc_run_user UNIQUE (run_id, user_id),
    CONSTRAINT fk_mcc_run FOREIGN KEY (run_id) REFERENCES mining_model_runs (id) ON DELETE CASCADE,
    CONSTRAINT fk_mcc_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_mcc_run_cluster ON mining_customer_clusters (run_id, cluster_id);
