package com.ndagani.pos.backoffice;

import com.ndagani.pos.dao.SalesDAO;
import com.ndagani.pos.model.DailySaleReportRow;
import com.ndagani.pos.model.ProductDailySalesReportRow;
import com.ndagani.pos.model.Sale;
import com.ndagani.pos.model.SaleItem;
import org.junit.jupiter.api.Test;

import javax.swing.JLabel;
import javax.swing.JProgressBar;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class DailySalesReportWorkerTest {

    @Test
    void shouldPublishRowsAndShowProductTotalsWhenComplete() throws Exception {
        ProductDailySalesReportRow row = new ProductDailySalesReportRow(
                7, "Bean Seeds", 3, new BigDecimal("1050.00"));
        WorkerResult result = runWorker(reportDao(List.of(row), null));

        assertEquals(1, result.tableModel().getRowCount());
        assertEquals("Bean Seeds", result.tableModel().getValueAt(0, 0));
        assertEquals(3, result.tableModel().getValueAt(0, 1));
        assertEquals(new BigDecimal("1050.00"), result.tableModel().getValueAt(0, 2));
        assertEquals("Products: 1 | Units sold: 3 | Revenue: KES 1,050.00", result.summary().getText());
        assertTrue(result.status().getText().startsWith("Loaded product sales report for "));
        assertEquals(100, result.progress().getValue());
        assertNull(result.error().get());
    }

    @Test
    void shouldReportEmptyDateWithoutRows() throws Exception {
        WorkerResult result = runWorker(reportDao(List.of(), null));

        assertEquals(0, result.tableModel().getRowCount());
        assertEquals("Products: 0 | Units sold: 0 | Revenue: KES 0.00", result.summary().getText());
        assertTrue(result.status().getText().startsWith("No product sales found for "));
        assertEquals(100, result.progress().getValue());
    }

    @Test
    void shouldSurfaceDatabaseFailureAndFinishProgress() throws Exception {
        WorkerResult result = runWorker(reportDao(List.of(), new SQLException("Database unavailable")));

        assertEquals(0, result.tableModel().getRowCount());
        assertEquals("Report unavailable.", result.summary().getText());
        assertEquals("Failed to load daily sales report.", result.status().getText());
        assertEquals("Database unavailable", result.error().get());
        assertFalse(result.progress().isIndeterminate());
    }

    private WorkerResult runWorker(SalesDAO dao) throws Exception {
        AtomicReference<WorkerResult> resultRef = new AtomicReference<>();
        CountDownLatch finished = new CountDownLatch(1);

        SwingUtilities.invokeAndWait(() -> {
            DefaultTableModel tableModel = new DefaultTableModel(
                    new Object[]{"Product", "Quantity Sold", "Amount Earned"}, 0);
            JLabel summary = new JLabel();
            JLabel status = new JLabel();
            JProgressBar progress = new JProgressBar(0, 100);
            AtomicReference<String> error = new AtomicReference<>();

            DailySalesReportWorker worker = new DailySalesReportWorker(
                    dao,
                    LocalDate.of(2026, 12, 9),
                    tableModel,
                    summary,
                    status,
                    progress,
                    message -> {
                        status.setText(message);
                        progress.setIndeterminate(false);
                        finished.countDown();
                    },
                    error::set
            );
            resultRef.set(new WorkerResult(tableModel, summary, status, progress, error));
            worker.execute();
        });

        assertTrue(finished.await(10, TimeUnit.SECONDS), "Report worker did not finish");
        return resultRef.get();
    }

    private SalesDAO reportDao(List<ProductDailySalesReportRow> rows, SQLException failure) {
        return new SalesDAO() {
            @Override
            public int saveSale(Sale sale, List<SaleItem> items) {
                return 0;
            }

            @Override
            public List<DailySaleReportRow> getSalesByDate(LocalDate date) {
                return List.of();
            }

            @Override
            public List<ProductDailySalesReportRow> getProductSalesByDate(LocalDate date) throws SQLException {
                if (failure != null) {
                    throw failure;
                }
                return rows;
            }

            @Override
            public BigDecimal getDailyTotal(LocalDate date) {
                return BigDecimal.ZERO;
            }
        };
    }

    private record WorkerResult(DefaultTableModel tableModel,
                                JLabel summary,
                                JLabel status,
                                JProgressBar progress,
                                AtomicReference<String> error) {
    }
}
