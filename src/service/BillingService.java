package service;

import model.Bill;
import java.util.ArrayList;

public class BillingService {
    private ArrayList<Bill> billHistory = new ArrayList<>();

    public void addBill(Bill bill) {
        billHistory.add(bill);
    }

    public void viewBillsByPlate(String plate) {
        System.out.println("Bills for plate: " + plate);
        for (Bill bill : billHistory) {
            if (plate.equals(bill.getPlateNumber())) {
                bill.printReceipt();
            }
        }
    }

    public void viewAllBills() {
        System.out.println("All Bills:");
        for (Bill bill : billHistory) {
            bill.printReceipt();
        }
    }

    public double getTotalRevenue() {
        double total = 0;
        for (Bill bill : billHistory) {
            total += bill.getTotalAmount();
        }
        return total;
    }

    public int getBillCount() { return billHistory.size(); }

    public ArrayList<Bill> getAllBills() { return billHistory; }
}
