package com.ndagani.pos.backoffice;

import org.junit.jupiter.api.Test;

import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.Color;
import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class BackOfficeRendererTest {

    @Test
    void kesPriceRendererShouldFormatCurrency() {
        BackOfficeApp.KesPriceRenderer renderer = new BackOfficeApp.KesPriceRenderer();
        JTable table = new JTable(new DefaultTableModel(new Object[][]{{"4200.00"}}, new Object[]{"Price"}));

        JLabel comp = (JLabel) renderer.getTableCellRendererComponent(
                table, new BigDecimal("4200.00"), false, false, 0, 0);

        assertEquals("KES 4,200.00", comp.getText());
    }

    @Test
    void lowStockRendererShouldUseRedTextWhenAtOrBelowReorderLevel() {
        DefaultTableModel model = new DefaultTableModel(
                new Object[][]{
                        {1, "DAP Fertilizer", "Fertilizers", new BigDecimal("4200.00"), 5, 10},
                        {2, "Maize Seeds", "Seeds", new BigDecimal("500.00"), 100, 20}
                },
                new Object[]{"ID", "Product Name", "Category", "Price", "Stock", "Reorder Level"}
        );
        JTable table = new JTable(model);
        BackOfficeApp.LowStockCellRenderer renderer = new BackOfficeApp.LowStockCellRenderer();

        JLabel lowStockComp = (JLabel) renderer.getTableCellRendererComponent(table, 5, false, false, 0, 4);
        assertEquals(Color.RED, lowStockComp.getForeground());

        JLabel normalStockComp = (JLabel) renderer.getTableCellRendererComponent(table, 100, false, false, 1, 4);
        assertNotEquals(Color.RED, normalStockComp.getForeground());
    }
}
