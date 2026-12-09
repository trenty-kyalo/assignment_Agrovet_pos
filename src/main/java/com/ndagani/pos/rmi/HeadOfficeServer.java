package com.ndagani.pos.rmi;

import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;

/**
 * Standalone Head Office RMI Server that starts an RMI registry on port 1099
 * and binds {@link HeadOfficeService}.
 */
public class HeadOfficeServer {

    public static final int RMI_PORT = 1099;
    public static final String SERVICE_NAME = "HeadOfficeService";

    public static void main(String[] args) {
        try {
            Registry registry = LocateRegistry.createRegistry(RMI_PORT);
            HeadOfficeService service = new HeadOfficeServiceImpl();
            registry.rebind(SERVICE_NAME, service);

            System.out.println("====================================================");
            System.out.println(" Ndagani Agrovet Head Office RMI Server Started");
            System.out.println(" Registry Port : " + RMI_PORT);
            System.out.println(" Service Name  : " + SERVICE_NAME);
            System.out.println(" Status        : Ready for POS branch synchronization");
            System.out.println("====================================================");

            // Keep server alive cleanly
            Thread.currentThread().join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.out.println("Head Office RMI Server shutting down.");
        } catch (Exception e) {
            System.err.println("Failed to start Head Office RMI Server: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
