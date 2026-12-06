package com.datn.pc_store.modules.analytics.repository;

import com.datn.pc_store.modules.product.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public interface AnalyticsProductRepository extends JpaRepository<Product, Long> {

    @Query(value = """
        SELECT 
            p.id AS productId,
            p.code AS productCode,
            p.name AS productName,
            COALESCE((SELECT c.name FROM categories c JOIN category_products cp ON c.id = cp.category_id WHERE cp.product_id = p.id LIMIT 1), 'Chưa phân loại') AS categoryName,
            COALESCE(SUM(sales.qty), 0) AS qtySold,
            COALESCE(SUM(sales.rev), 0) AS revenue,
            COALESCE(SUM(sales.cost), 0) AS cogs,
            (COALESCE(SUM(sales.rev), 0) - COALESCE(SUM(sales.cost), 0)) AS grossProfit
        FROM products p
        JOIN (
            SELECT 
                oi.product_id AS product_id,
                oi.quantity AS qty,
                oi.subtotal AS rev,
                COALESCE(cogs_table.cost, 0) AS cost
            FROM order_items oi
            JOIN orders o ON oi.order_id = o.id
            JOIN invoices i ON i.order_id = o.id
            LEFT JOIN (
                SELECT 
                    ois.order_item_id,
                    SUM(ri.actual_unit_cost) AS cost
                FROM order_item_serial ois
                JOIN product_serials ps ON ois.product_serial_id = ps.id
                JOIN receipt_items ri ON ps.receipt_item_id = ri.id
                GROUP BY ois.order_item_id
            ) cogs_table ON cogs_table.order_item_id = oi.id
            WHERE i.status = 2 
              AND i.invoice_date >= :fromTime 
              AND i.invoice_date <= :toTime
            UNION ALL
            SELECT 
                wp.product_id AS product_id,
                wp.quantity AS qty,
                (wp.unit_cost * wp.quantity) AS rev,
                COALESCE(wr_cogs_table.cost, 0) AS cost
            FROM warranty_parts wp
            JOIN warranty_request wr ON wp.warranty_request_id = wr.id
            JOIN invoices i ON i.warranty_request_id = wr.id
            LEFT JOIN (
                SELECT 
                    wps.warranty_part_id,
                    SUM(ri.actual_unit_cost) AS cost
                FROM warranty_part_serial wps
                JOIN product_serials ps ON wps.product_serial_id = ps.id
                JOIN receipt_items ri ON ps.receipt_item_id = ri.id
                GROUP BY wps.warranty_part_id
            ) wr_cogs_table ON wr_cogs_table.warranty_part_id = wp.id
            WHERE wp.status = 2 
              AND wp.product_id IS NOT NULL
              AND i.status = 2 
              AND i.invoice_date >= :fromTime 
              AND i.invoice_date <= :toTime
        ) sales ON p.id = sales.product_id
        GROUP BY p.id, p.code, p.name
        ORDER BY qtySold DESC
        LIMIT :limit
        """, nativeQuery = true)
    List<Object[]> queryTopSellingProducts(@Param("fromTime") Instant fromTime, @Param("toTime") Instant toTime, @Param("limit") int limit);

    @Query(value = """
        SELECT 
            p.id AS productId,
            p.code AS productCode,
            p.name AS productName,
            COALESCE((SELECT c.name FROM categories c JOIN category_products cp ON c.id = cp.category_id WHERE cp.product_id = p.id LIMIT 1), 'Chưa phân loại') AS categoryName,
            COALESCE(SUM(sales.qty), 0) AS qtySold,
            COALESCE(SUM(sales.rev), 0) AS revenue,
            COALESCE(SUM(sales.cost), 0) AS cogs,
            (COALESCE(SUM(sales.rev), 0) - COALESCE(SUM(sales.cost), 0)) AS grossProfit
        FROM products p
        JOIN (
            SELECT 
                oi.product_id AS product_id,
                oi.quantity AS qty,
                oi.subtotal AS rev,
                COALESCE(cogs_table.cost, 0) AS cost
            FROM order_items oi
            JOIN orders o ON oi.order_id = o.id
            JOIN invoices i ON i.order_id = o.id
            LEFT JOIN (
                SELECT 
                    ois.order_item_id,
                    SUM(ri.actual_unit_cost) AS cost
                FROM order_item_serial ois
                JOIN product_serials ps ON ois.product_serial_id = ps.id
                JOIN receipt_items ri ON ps.receipt_item_id = ri.id
                GROUP BY ois.order_item_id
            ) cogs_table ON cogs_table.order_item_id = oi.id
            WHERE i.status = 2 
              AND i.invoice_date >= :fromTime 
              AND i.invoice_date <= :toTime
            UNION ALL
            SELECT 
                wp.product_id AS product_id,
                wp.quantity AS qty,
                (wp.unit_cost * wp.quantity) AS rev,
                COALESCE(wr_cogs_table.cost, 0) AS cost
            FROM warranty_parts wp
            JOIN warranty_request wr ON wp.warranty_request_id = wr.id
            JOIN invoices i ON i.warranty_request_id = wr.id
            LEFT JOIN (
                SELECT 
                    wps.warranty_part_id,
                    SUM(ri.actual_unit_cost) AS cost
                FROM warranty_part_serial wps
                JOIN product_serials ps ON wps.product_serial_id = ps.id
                JOIN receipt_items ri ON ps.receipt_item_id = ri.id
                GROUP BY wps.warranty_part_id
            ) wr_cogs_table ON wr_cogs_table.warranty_part_id = wp.id
            WHERE wp.status = 2 
              AND wp.product_id IS NOT NULL
              AND i.status = 2 
              AND i.invoice_date >= :fromTime 
              AND i.invoice_date <= :toTime
        ) sales ON p.id = sales.product_id
        GROUP BY p.id, p.code, p.name
        ORDER BY grossProfit DESC
        LIMIT :limit
        """, nativeQuery = true)
    List<Object[]> queryTopGrossProfitProducts(@Param("fromTime") Instant fromTime, @Param("toTime") Instant toTime, @Param("limit") int limit);

    @Query(value = """
        SELECT 
            p.id AS productId,
            p.code AS productCode,
            p.name AS productName,
            COALESCE((SELECT c.name FROM categories c JOIN category_products cp ON c.id = cp.category_id WHERE cp.product_id = p.id LIMIT 1), 'Chưa phân loại') AS categoryName,
            COALESCE((SELECT b.name FROM brands b WHERE b.id = p.brand_id), 'Chưa rõ') AS brandName,
            COALESCE(SUM(sales.qty), 0) AS qtySold,
            COALESCE(SUM(sales.rev), 0) AS revenue,
            COALESCE(SUM(sales.cost), 0) AS cogs,
            (COALESCE(SUM(sales.rev), 0) - COALESCE(SUM(sales.cost), 0)) AS grossProfit,
            (
                SELECT COUNT(ps.id)
                FROM product_serials ps
                WHERE ps.product_id = p.id AND ps.status IN (0, 2) AND ps.is_terminated = 0
            ) AS currentStock,
            (
                SELECT COUNT(wr.id)
                FROM warranty_request wr
                JOIN warranty w ON wr.warranty_id = w.id
                JOIN order_item_serial ois ON w.order_item_serial_id = ois.id
                JOIN product_serials ps ON ois.product_serial_id = ps.id
                WHERE ps.product_id = p.id
            ) AS warrantyCount
        FROM products p
        LEFT JOIN (
            SELECT 
                oi.product_id AS product_id,
                oi.quantity AS qty,
                oi.subtotal AS rev,
                COALESCE(cogs_table.cost, 0) AS cost
            FROM order_items oi
            JOIN orders o ON oi.order_id = o.id
            JOIN invoices i ON i.order_id = o.id
            LEFT JOIN (
                SELECT 
                    ois.order_item_id,
                    SUM(ri.actual_unit_cost) AS cost
                FROM order_item_serial ois
                JOIN product_serials ps ON ois.product_serial_id = ps.id
                JOIN receipt_items ri ON ps.receipt_item_id = ri.id
                GROUP BY ois.order_item_id
            ) cogs_table ON cogs_table.order_item_id = oi.id
            WHERE i.status = 2 
              AND i.invoice_date >= :fromTime 
              AND i.invoice_date <= :toTime
            UNION ALL
            SELECT 
                wp.product_id AS product_id,
                wp.quantity AS qty,
                (wp.unit_cost * wp.quantity) AS rev,
                COALESCE(wr_cogs_table.cost, 0) AS cost
            FROM warranty_parts wp
            JOIN warranty_request wr ON wp.warranty_request_id = wr.id
            JOIN invoices i ON i.warranty_request_id = wr.id
            LEFT JOIN (
                SELECT 
                    wps.warranty_part_id,
                    SUM(ri.actual_unit_cost) AS cost
                FROM warranty_part_serial wps
                JOIN product_serials ps ON wps.product_serial_id = ps.id
                JOIN receipt_items ri ON ps.receipt_item_id = ri.id
                GROUP BY wps.warranty_part_id
            ) wr_cogs_table ON wr_cogs_table.warranty_part_id = wp.id
            WHERE wp.status = 2 
              AND wp.product_id IS NOT NULL
              AND i.status = 2 
              AND i.invoice_date >= :fromTime 
              AND i.invoice_date <= :toTime
        ) sales ON p.id = sales.product_id
        WHERE p.is_deleted = 0
        GROUP BY p.id, p.code, p.name, p.brand_id
        ORDER BY revenue DESC
        LIMIT 100
        """, nativeQuery = true)
    List<Object[]> queryProductPerformanceMatrix(@Param("fromTime") Instant fromTime, @Param("toTime") Instant toTime);
}
