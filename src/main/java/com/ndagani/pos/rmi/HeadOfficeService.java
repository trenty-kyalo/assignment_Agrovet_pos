package com.ndagani.pos.rmi;

import java.rmi.Remote;
import java.rmi.RemoteException;
import java.time.LocalDate;
import java.util.List;

/**
 * Java RMI remote service interface exposed by the Ndagani Agrovet Head Office server.
 */
public interface HeadOfficeService extends Remote {

    /**
     * Retrieves pending product price updates from head office.
     *
     * @return immutable list of {@link PriceUpdate} entries
     * @throws RemoteException if the RMI call fails or head office is unreachable
     */
    List<PriceUpdate> getPriceUpdates() throws RemoteException;

    /**
     * Submits a branch's daily sales total to the head office server.
     *
     * @param branchCode branch identifier (for example {@code "NDAGANI-01"})
     * @param date       business date for the reported total
     * @param total      total sales amount in KES
     * @throws RemoteException if the RMI call fails or head office is unreachable
     */
    void submitDailyTotal(String branchCode, LocalDate date, double total) throws RemoteException;
}
