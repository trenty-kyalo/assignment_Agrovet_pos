package com.ndagani.pos.rmi;

import com.ndagani.pos.dao.ProductDAO;
import com.ndagani.pos.dao.SalesDAO;
import com.ndagani.pos.model.DailySaleReportRow;
import com.ndagani.pos.model.Product;
import com.ndagani.pos.model.ProductDailySalesReportRow;
import com.ndagani.pos.model.Sale;
import com.ndagani.pos.model.SaleItem;
import com.ndagani.pos.viewmodel.PosViewModel;
import com.ndagani.pos.viewmodel.PosViewModel.RmiSyncResult;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.rmi.server.UnicastRemoteObject;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class HeadOfficeRmiTest {

    @Test
    void shouldSyncWithHeadOfficeWhenOnlineAndReportOfflineWhenUnreachable() throws Exception {
        int testPort = 11099;
        HeadOfficeServiceImpl impl = new HeadOfficeServiceImpl();
        Registry registry = LocateRegistry.createRegistry(testPort);
        registry.rebind(HeadOfficeServer.SERVICE_NAME, impl);

        Map<Integer, BigDecimal> updatedPrices = new HashMap<>();
        ProductDAO stubProductDAO = new ProductDAO() {
            @Override public List<Product> getAllProducts() { return List.of(); }
            @Override public List<Product> searchProducts(String query) { return List.of(); }
            @Override public Product getProductById(int productId) { return null; }
            @Override public int addProduct(Product product) { return 0; }
            @Override public boolean updateProduct(Product product) { return false; }
            @Override public boolean updateProductPrice(int productId, BigDecimal newPrice) {
                updatedPrices.put(productId, newPrice);
                return true;
            }
            @Override public boolean deleteProduct(int productId) { return false; }
        };

        SalesDAO stubSalesDAO = new SalesDAO() {
            @Override public int saveSale(Sale sale, List<SaleItem> items) { return 0; }
            @Override public List<DailySaleReportRow> getSalesByDate(LocalDate date) { return List.of(); }
            @Override public List<ProductDailySalesReportRow> getProductSalesByDate(LocalDate date) { return List.of(); }
            @Override public BigDecimal getDailyTotal(LocalDate date) { return new BigDecimal("12500.00"); }
        };

        PosViewModel vm = new PosViewModel(stubProductDAO, stubSalesDAO);
        LocalDate today = LocalDate.now();

        try {
            RmiSyncResult onlineResult = vm.syncWithHeadOffice("NDAGANI-01", today, "localhost", testPort);
            assertTrue(onlineResult.online());
            assertEquals(2, onlineResult.updatedProducts());
            assertEquals(12500.00, onlineResult.submittedTotal(), 0.001);
            assertEquals(new BigDecimal("4250.00"), updatedPrices.get(1));
            assertEquals(12500.00, impl.getSubmittedTotalsSnapshot().get("NDAGANI-01:" + today), 0.001);

            // Verify offline handling against an unused port
            RmiSyncResult offlineResult = vm.syncWithHeadOffice("NDAGANI-01", today, "localhost", 11999);
            assertFalse(offlineResult.online());
            assertEquals("Head office offline", offlineResult.message());
        } finally {
            UnicastRemoteObject.unexportObject(impl, true);
        }
    }
}
