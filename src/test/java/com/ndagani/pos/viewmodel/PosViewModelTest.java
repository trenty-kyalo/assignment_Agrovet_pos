package com.ndagani.pos.viewmodel;

import com.ndagani.pos.dao.InsufficientStockException;
import com.ndagani.pos.dao.ProductDAO;
import com.ndagani.pos.dao.SalesDAO;
import com.ndagani.pos.model.DailySaleReportRow;
import com.ndagani.pos.model.Product;
import com.ndagani.pos.model.ProductDailySalesReportRow;
import com.ndagani.pos.model.Sale;
import com.ndagani.pos.model.SaleItem;
import com.ndagani.pos.model.User;
import com.ndagani.pos.payment.CashPayment;
import com.ndagani.pos.payment.MpesaPayment;
import com.ndagani.pos.viewmodel.PosViewModel.CheckoutResult;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PosViewModelTest {

    private static final Product SAMPLE_PRODUCT =
            new Product(1, "DAP Fertilizer", "Fertilizers", new BigDecimal("4200.00"), 10, 5);

    private static final class StubProductDAO implements ProductDAO {
        @Override public List<Product> getAllProducts() { return List.of(SAMPLE_PRODUCT); }
        @Override public List<Product> searchProducts(String query) { return List.of(SAMPLE_PRODUCT); }
        @Override public Product getProductById(int productId) { return SAMPLE_PRODUCT; }
        @Override public int addProduct(Product product) { return 0; }
        @Override public boolean updateProduct(Product product) { return false; }
        @Override public boolean updateProductPrice(int productId, BigDecimal newPrice) { return false; }
        @Override public boolean deleteProduct(int productId) { return false; }
    }

    private static final class RecordingSalesDAO implements SalesDAO {
        Sale lastSale;
        List<SaleItem> lastItems;
        boolean failStock;

        @Override
        public int saveSale(Sale sale, List<SaleItem> items) throws SQLException {
            if (failStock) {
                throw new InsufficientStockException("Insufficient stock");
            }
            this.lastSale = sale;
            this.lastItems = items;
            return 42;
        }

        @Override public List<DailySaleReportRow> getSalesByDate(LocalDate date) { return List.of(); }
        @Override public List<ProductDailySalesReportRow> getProductSalesByDate(LocalDate date) { return List.of(); }
        @Override public BigDecimal getDailyTotal(LocalDate date) { return BigDecimal.ZERO; }
    }

    @Test
    void shouldValidatePositiveWholeNumberNotExceedingStock() {
        PosViewModel vm = new PosViewModel(new StubProductDAO(), new RecordingSalesDAO());

        assertFalse(vm.validateQuantity("0", SAMPLE_PRODUCT).valid());
        assertFalse(vm.validateQuantity("-2", SAMPLE_PRODUCT).valid());
        assertFalse(vm.validateQuantity("2.5", SAMPLE_PRODUCT).valid());
        assertFalse(vm.validateQuantity("abc", SAMPLE_PRODUCT).valid());
        assertFalse(vm.validateQuantity("11", SAMPLE_PRODUCT).valid());

        assertTrue(vm.validateQuantity("4", SAMPLE_PRODUCT).valid());
        vm.addToCart(SAMPLE_PRODUCT, 4);
        assertEquals(16800.00, vm.getTotalAmount(), 0.001);

        // Only 6 remaining in stock because 4 are already in the cart
        assertFalse(vm.validateQuantity("7", SAMPLE_PRODUCT).valid());
        assertTrue(vm.validateQuantity("6", SAMPLE_PRODUCT).valid());
    }

    @Test
    void shouldCheckoutPolymorphicallyForCashAndMpesa() throws SQLException {
        RecordingSalesDAO salesDAO = new RecordingSalesDAO();
        PosViewModel vm = new PosViewModel(new StubProductDAO(), salesDAO);
        User cashier = new User(3, "cashier", "hash", "CASHIER", true);

        vm.addToCart(SAMPLE_PRODUCT, 2); // 8400.00
        CheckoutResult cashResult = vm.processCheckout(cashier, new CashPayment(9000.00), List.copyOf(vm.getCartItems()));
        assertEquals(42, cashResult.saleId());
        assertEquals(600.00, cashResult.receipt().getChange(), 0.001);
        assertEquals("CASH", salesDAO.lastSale.getPaymentMethod());
        assertNull(salesDAO.lastSale.getMpesaCode());

        CheckoutResult mpesaResult = vm.processCheckout(cashier, new MpesaPayment("ab12cd34ef"), List.copyOf(vm.getCartItems()));
        assertEquals("MPESA", mpesaResult.receipt().getPaymentMethod());
        assertEquals("AB12CD34EF", salesDAO.lastSale.getMpesaCode());
    }
}
