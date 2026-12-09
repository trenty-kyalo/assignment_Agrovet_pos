package com.ndagani.pos.rmi;

import java.math.BigDecimal;
import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Remote implementation of {@link HeadOfficeService} running on the Head Office RMI server.
 */
public class HeadOfficeServiceImpl extends UnicastRemoteObject implements HeadOfficeService {

    private final Map<String, Double> submittedTotals = new ConcurrentHashMap<>();

    public HeadOfficeServiceImpl() throws RemoteException {
        super();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<PriceUpdate> getPriceUpdates() throws RemoteException {
        LocalDate today = LocalDate.now();
        List<PriceUpdate> updates = List.of(
                new PriceUpdate(1, "DAP Fertilizer", new BigDecimal("4250.00"), today),
                new PriceUpdate(6, "Maize Seeds", new BigDecimal("520.00"), today)
        );
        System.out.println("[HeadOffice] Served " + updates.size() + " price update(s) to branch POS.");
        return updates;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void submitDailyTotal(String branchCode, LocalDate date, double total) throws RemoteException {
        String key = branchCode + ":" + date;
        submittedTotals.put(key, total);
        System.out.printf("[HeadOffice] Received daily total from %s for %s: KES %,.2f%n",
                branchCode, date, total);
    }

    public Map<String, Double> getSubmittedTotalsSnapshot() {
        return Map.copyOf(submittedTotals);
    }
}
