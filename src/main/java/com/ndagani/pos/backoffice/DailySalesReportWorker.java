package com.ndagani.pos.backoffice;

import com.ndagani.pos.dao.SalesDAO;
import com.ndagani.pos.model.ProductDailySalesReportRow;

import javax.swing.JLabel;
import javax.swing.JProgressBar;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

final class DailySalesReportWorker extends SwingWorker<List<ProductDailySalesReportRow>, ProductDailySalesReportRow> {

    private final SalesDAO salesDAO;
    private final LocalDate date;
    private final DefaultTableModel tableModel;
    private final JLabel summaryLabel;
    private final JLabel statusLabel;
    private final JProgressBar progressBar;
    private final Consumer<String> statusHandler;
    private final Consumer<String> errorHandler;

    DailySalesReportWorker(SalesDAO salesDAO,
                           LocalDate date,
                           DefaultTableModel tableModel,
                           JLabel summaryLabel,
                           JLabel statusLabel,
                           JProgressBar progressBar,
                           Consumer<String> statusHandler,
                           Consumer<String> errorHandler) {
        this.salesDAO = salesDAO;
        this.date = date;
        this.tableModel = tableModel;
        this.summaryLabel = summaryLabel;
        this.statusLabel = statusLabel;
        this.progressBar = progressBar;
        this.statusHandler = statusHandler;
        this.errorHandler = errorHandler;

        addPropertyChangeListener(event -> {
            if ("progress".equals(event.getPropertyName())) {
                progressBar.setIndeterminate(false);
                progressBar.setValue((Integer) event.getNewValue());
            }
        });
    }

    @Override
    protected List<ProductDailySalesReportRow> doInBackground() throws Exception {
        setProgress(0);
        List<ProductDailySalesReportRow> rows = salesDAO.getProductSalesByDate(date);
        if (rows.isEmpty()) {
            setProgress(100);
            return rows;
        }

        for (int i = 0; i < rows.size(); i++) {
            publish(rows.get(i));
            setProgress((int) (((i + 1) * 100.0) / rows.size()));
        }
        return rows;
    }

    @Override
    protected void process(List<ProductDailySalesReportRow> chunks) {
        for (ProductDailySalesReportRow row : chunks) {
            tableModel.addRow(new Object[]{row.getProductName(), row.getQuantitySold(), row.getAmountEarned()});
        }
        statusLabel.setText("Loaded " + tableModel.getRowCount() + " product row(s)...");
    }

    @Override
    protected void done() {
        try {
            List<ProductDailySalesReportRow> rows = get();
            int totalQuantity = 0;
            BigDecimal totalRevenue = BigDecimal.ZERO;
            for (ProductDailySalesReportRow row : rows) {
                totalQuantity += row.getQuantitySold();
                totalRevenue = totalRevenue.add(row.getAmountEarned());
            }
            summaryLabel.setText(String.format(
                    "Products: %d | Units sold: %d | Revenue: %s",
                    rows.size(), totalQuantity, BackOfficeApp.formatKes(totalRevenue)
            ));
            statusHandler.accept(rows.isEmpty()
                    ? "No product sales found for " + date + "."
                    : "Loaded product sales report for " + date + ".");
            progressBar.setValue(100);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            summaryLabel.setText("Report unavailable.");
            statusHandler.accept("Sales report interrupted.");
        } catch (CancellationException ex) {
            summaryLabel.setText("Report unavailable.");
            statusHandler.accept("Sales report cancelled.");
        } catch (ExecutionException ex) {
            summaryLabel.setText("Report unavailable.");
            Throwable cause = ex.getCause();
            errorHandler.accept(cause != null && cause.getMessage() != null
                    ? cause.getMessage()
                    : "Unable to load the daily sales report.");
            statusHandler.accept("Failed to load daily sales report.");
        }
    }
}
