import java.io.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * StockTradingApp.java
 * Console-based Stock Trading Platform
 * Features:
 * - Market with stocks
 * - Buy/Sell operations
 * - Portfolio tracking
 * - Transaction history
 * - File persistence
 */
public class StockTradingApp implements Serializable {

    private static final long serialVersionUID = 1L;

    // ---------- Models ----------
    static class Stock implements Serializable {
        private static final long serialVersionUID = 1L;
        String symbol;
        String name;
        BigDecimal price;

        public Stock(String symbol, String name, BigDecimal price) {
            this.symbol = symbol;
            this.name = name;
            this.price = price.setScale(2, RoundingMode.HALF_UP);
        }

        public void updatePriceRandomly() {
            double changePercent = (Math.random() - 0.5) * 0.1; // ±5%
            BigDecimal change = price.multiply(BigDecimal.valueOf(changePercent));
            price = price.add(change).setScale(2, RoundingMode.HALF_UP);
            if (price.compareTo(BigDecimal.ZERO) < 1) price = BigDecimal.ONE; // minimum $1
        }

        public String toString() {
            return String.format("%-6s %-20s $%10s", symbol, name, price);
        }
    }

    static class Transaction implements Serializable {
        private static final long serialVersionUID = 1L;
        enum Type { BUY, SELL }
        Type type;
        String symbol;
        int quantity;
        BigDecimal pricePerShare;
        LocalDateTime time;
        BigDecimal total;

        public Transaction(Type type, String symbol, int quantity, BigDecimal pricePerShare) {
            this.type = type;
            this.symbol = symbol;
            this.quantity = quantity;
            this.pricePerShare = pricePerShare.setScale(2, RoundingMode.HALF_UP);
            this.time = LocalDateTime.now();
            this.total = pricePerShare.multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.HALF_UP);
        }

        public String toString() {
            DateTimeFormatter f = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
            return String.format("%s | %s %4d @ $%7s = $%8s | %s",
                    f.format(time), type, quantity, pricePerShare, total, symbol);
        }
    }

    static class User implements Serializable {
        private static final long serialVersionUID = 1L;
        String name;
        BigDecimal cash;
        Map<String, Integer> holdings;
        List<Transaction> transactions;

        public User(String name, BigDecimal cash) {
            this.name = name;
            this.cash = cash.setScale(2, RoundingMode.HALF_UP);
            this.holdings = new HashMap<>();
            this.transactions = new ArrayList<>();
        }

        public int getShares(String symbol) {
            return holdings.getOrDefault(symbol, 0);
        }

        public void addShares(String symbol, int qty) {
            holdings.put(symbol, getShares(symbol) + qty);
        }

        public void removeShares(String symbol, int qty) {
            int current = getShares(symbol);
            if (qty >= current) holdings.remove(symbol);
            else holdings.put(symbol, current - qty);
        }

        public BigDecimal portfolioValue(Market market) {
            BigDecimal total = cash;
            for (Map.Entry<String, Integer> e : holdings.entrySet()) {
                Stock s = market.getStock(e.getKey());
                if (s != null) total = total.add(s.price.multiply(BigDecimal.valueOf(e.getValue())));
            }
            return total.setScale(2, RoundingMode.HALF_UP);
        }
    }

    static class Market implements Serializable {
        private static final long serialVersionUID = 1L;
        Map<String, Stock> stocks;

        public Market() {
            stocks = new HashMap<>();
        }

        public void addStock(Stock stock) {
            stocks.put(stock.symbol, stock);
        }

        public Stock getStock(String symbol) {
            return stocks.get(symbol);
        }

        public void updatePrices() {
            for (Stock s : stocks.values()) s.updatePriceRandomly();
        }

        public void displayMarket() {
            System.out.println("\n--- Market Data ---");
            System.out.printf("%-6s %-20s %10s\n", "Symbol", "Name", "Price");
            for (Stock s : stocks.values()) System.out.println(s);
        }
    }

    // ---------- File Persistence ----------
    static void saveUser(User user) {
        try (ObjectOutputStream out = new ObjectOutputStream(new FileOutputStream("portfolio.dat"))) {
            out.writeObject(user);
        } catch (IOException e) {
            System.out.println("Error saving portfolio: " + e.getMessage());
        }
    }

    static User loadUser(String name) {
        try (ObjectInputStream in = new ObjectInputStream(new FileInputStream("portfolio.dat"))) {
            return (User) in.readObject();
        } catch (Exception e) {
            // no previous file
            return new User(name, BigDecimal.valueOf(10000)); // starting cash $10,000
        }
    }

    // ---------- Main Menu ----------
    public static void main(String[] args) {
        Scanner sc = new Scanner(System.in);
        System.out.print("Enter your name: ");
        String username = sc.nextLine();
        User user = loadUser(username);
        Market market = new Market();

        // Add some sample stocks
        market.addStock(new Stock("AAPL", "Apple Inc.", BigDecimal.valueOf(150)));
        market.addStock(new Stock("GOOG", "Alphabet Inc.", BigDecimal.valueOf(2800)));
        market.addStock(new Stock("TSLA", "Tesla Motors", BigDecimal.valueOf(750)));
        market.addStock(new Stock("AMZN", "Amazon.com", BigDecimal.valueOf(3400)));

        boolean running = true;
        while (running) {
            market.updatePrices();
            System.out.println("\n--- Stock Trading Platform ---");
            System.out.println("1. View Market");
            System.out.println("2. Buy Stock");
            System.out.println("3. Sell Stock");
            System.out.println("4. View Portfolio");
            System.out.println("5. Transaction History");
            System.out.println("6. Exit");
            System.out.print("Enter choice: ");
            String choice = sc.nextLine();

            switch (choice) {
                case "1":
                    market.displayMarket();
                    break;
                case "2":
                    System.out.print("Enter stock symbol to buy: ");
                    String buySymbol = sc.nextLine().toUpperCase();
                    Stock buyStock = market.getStock(buySymbol);
                    if (buyStock == null) {
                        System.out.println("Stock not found!");
                        break;
                    }
                    System.out.print("Enter quantity: ");
                    int buyQty = Integer.parseInt(sc.nextLine());
                    BigDecimal cost = buyStock.price.multiply(BigDecimal.valueOf(buyQty));
                    if (cost.compareTo(user.cash) > 0) {
                        System.out.println("Not enough cash!");
                    } else {
                        user.cash = user.cash.subtract(cost);
                        user.addShares(buySymbol, buyQty);
                        user.transactions.add(new Transaction(Transaction.Type.BUY, buySymbol, buyQty, buyStock.price));
                        System.out.println("Bought " + buyQty + " shares of " + buySymbol);
                    }
                    break;
                case "3":
                    System.out.print("Enter stock symbol to sell: ");
                    String sellSymbol = sc.nextLine().toUpperCase();
                    Stock sellStock = market.getStock(sellSymbol);
                    if (sellStock == null) {
                        System.out.println("Stock not found!");
                        break;
                    }
                    System.out.print("Enter quantity: ");
                    int sellQty = Integer.parseInt(sc.nextLine());
                    int owned = user.getShares(sellSymbol);
                    if (sellQty > owned) {
                        System.out.println("You don't own enough shares!");
                    } else {
                        BigDecimal gain = sellStock.price.multiply(BigDecimal.valueOf(sellQty));
                        user.cash = user.cash.add(gain);
                        user.removeShares(sellSymbol, sellQty);
                        user.transactions.add(new Transaction(Transaction.Type.SELL, sellSymbol, sellQty, sellStock.price));
                        System.out.println("Sold " + sellQty + " shares of " + sellSymbol);
                    }
                    break;
                case "4":
                    System.out.println("\n--- Portfolio ---");
                    System.out.println("Cash: $" + user.cash);
                    System.out.printf("%-6s %-10s %-10s\n", "Symbol", "Shares", "Value");
                    for (String sym : user.holdings.keySet()) {
                        int qty = user.getShares(sym);
                        Stock s = market.getStock(sym);
                        BigDecimal val = s.price.multiply(BigDecimal.valueOf(qty));
                        System.out.printf("%-6s %-10d $%-10s\n", sym, qty, val);
                    }
                    System.out.println("Total Portfolio Value: $" + user.portfolioValue(market));
                    break;
                case "5":
                    System.out.println("\n--- Transaction History ---");
                    for (Transaction t : user.transactions) System.out.println(t);
                    break;
                case "6":
                    saveUser(user);
                    System.out.println("Portfolio saved. Goodbye!");
                    running = false;
                    break;
                default:
                    System.out.println("Invalid choice!");
            }
        }
        sc.close();
    }
}
