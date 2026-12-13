package com.expensetracker.core.categories;

import java.util.List;

/** The category tree every new account starts with, tuned for spending in India. */
final class DefaultCategories {

    record Node(String key, String name, CategoryKind kind, String icon, String colour, List<Node> children) {

        static Node of(String key, String name, CategoryKind kind, String icon, String colour, Node... children) {
            return new Node(key, name, kind, icon, colour, List.of(children));
        }

        static Node leaf(String key, String name, String icon) {
            return new Node(key, name, null, icon, null, List.of());
        }
    }

    private static final CategoryKind E = CategoryKind.EXPENSE;
    private static final CategoryKind I = CategoryKind.INCOME;
    private static final CategoryKind T = CategoryKind.TRANSFER;

    static final List<Node> TREE = List.of(
            Node.of("food", "Food & dining", E, "utensils", "#f97316",
                    Node.leaf("food.restaurants", "Restaurants", "utensils"),
                    Node.leaf("food.delivery", "Food delivery", "bike"),
                    Node.leaf("food.cafes", "Cafes & snacks", "coffee")),
            Node.of("groceries", "Groceries", E, "shopping-basket", "#22c55e"),
            Node.of("transport", "Transport", E, "car", "#3b82f6",
                    Node.leaf("transport.fuel", "Fuel", "fuel"),
                    Node.leaf("transport.cab", "Cab & auto", "car-taxi"),
                    Node.leaf("transport.public", "Metro & bus", "train"),
                    Node.leaf("transport.parking", "Parking & tolls", "parking")),
            Node.of("housing", "Rent & housing", E, "home", "#a855f7",
                    Node.leaf("housing.rent", "Rent", "key"),
                    Node.leaf("housing.maintenance", "Maintenance", "wrench")),
            Node.of("utilities", "Utilities", E, "bolt", "#eab308",
                    Node.leaf("utilities.electricity", "Electricity", "bolt"),
                    Node.leaf("utilities.water", "Water", "droplet"),
                    Node.leaf("utilities.gas", "Gas / LPG", "flame")),
            Node.of("connectivity", "Mobile & internet", E, "smartphone", "#06b6d4",
                    Node.leaf("connectivity.mobile", "Mobile recharge", "smartphone"),
                    Node.leaf("connectivity.broadband", "Broadband", "wifi"),
                    Node.leaf("connectivity.dth", "DTH / cable", "tv")),
            Node.of("shopping", "Shopping", E, "bag", "#ec4899",
                    Node.leaf("shopping.clothing", "Clothing", "shirt"),
                    Node.leaf("shopping.electronics", "Electronics", "laptop"),
                    Node.leaf("shopping.home", "Home & kitchen", "sofa")),
            Node.of("entertainment", "Entertainment", E, "film", "#8b5cf6",
                    Node.leaf("entertainment.movies", "Movies & events", "ticket"),
                    Node.leaf("entertainment.subscriptions", "Subscriptions", "repeat")),
            Node.of("health", "Health", E, "heart-pulse", "#ef4444",
                    Node.leaf("health.doctor", "Doctor & tests", "stethoscope"),
                    Node.leaf("health.medicines", "Medicines", "pill"),
                    Node.leaf("health.insurance", "Insurance", "shield")),
            Node.of("education", "Education", E, "graduation-cap", "#0ea5e9",
                    Node.leaf("education.fees", "Fees", "school"),
                    Node.leaf("education.courses", "Books & courses", "book")),
            Node.of("travel", "Travel", E, "plane", "#14b8a6",
                    Node.leaf("travel.tickets", "Flights & trains", "plane"),
                    Node.leaf("travel.stays", "Hotels & stays", "bed")),
            Node.of("emi", "EMI & loans", E, "landmark", "#64748b"),
            Node.of("personal", "Personal care", E, "sparkles", "#f472b6"),
            Node.of("gifts", "Gifts & donations", E, "gift", "#fb7185"),
            Node.of("other", "Other", E, "circle", "#9ca3af"),
            Node.of("income", "Income", I, "wallet", "#16a34a",
                    Node.leaf("income.salary", "Salary", "briefcase"),
                    Node.leaf("income.freelance", "Freelance", "laptop"),
                    Node.leaf("income.interest", "Interest & dividends", "percent"),
                    Node.leaf("income.refunds", "Refunds & cashback", "rotate-ccw"),
                    Node.leaf("income.other", "Other income", "plus")),
            Node.of("transfers", "Transfers", T, "arrow-left-right", "#78716c",
                    Node.leaf("transfers.self", "Between my accounts", "arrow-left-right"),
                    Node.leaf("transfers.card", "Credit card bill", "credit-card"),
                    Node.leaf("transfers.investments", "Investments & savings", "piggy-bank")));

    private DefaultCategories() {
    }
}
