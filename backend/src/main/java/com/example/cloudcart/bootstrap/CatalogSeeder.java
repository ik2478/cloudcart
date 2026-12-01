package com.example.cloudcart.bootstrap;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.stereotype.Component;

import com.example.cloudcart.dto.ProductRequest;
import com.example.cloudcart.model.Product;
import com.example.cloudcart.repository.ProductRepository;
import com.example.cloudcart.service.ProductService;

/**
 * Fills an empty catalog with sample products, each with a generated SVG image stored in S3.
 * Runs after all beans exist (so after {@link AwsResourceInitializer}) and before the web server starts.
 */
@Component
public class CatalogSeeder implements SmartInitializingSingleton {

    private static final Logger log = LoggerFactory.getLogger(CatalogSeeder.class);

    private record Seed(String name, String category, String price, int stock, String description,
                        String from, String to, String glyph) {}

    private static final List<Seed> SEEDS = List.of(
            new Seed("Aurora Wireless Headphones", "Audio", "149.00", 25,
                    "Over-ear headphones with active noise cancelling and 30-hour battery life.",
                    "#6d28d9", "#db2777", "headphones"),
            new Seed("Pulse Smartwatch", "Wearables", "219.00", 12,
                    "Heart-rate, sleep and GPS tracking in an aluminium case with a week of battery.",
                    "#0f766e", "#22c55e", "watch"),
            new Seed("Nimbus Mechanical Keyboard", "Computing", "129.50", 40,
                    "75% layout, hot-swappable switches and a solid gasket-mounted feel.",
                    "#1e3a8a", "#38bdf8", "keyboard"),
            new Seed("Lumen Desk Lamp", "Home", "59.99", 60,
                    "Dimmable LED lamp with adjustable colour temperature and a USB-C port.",
                    "#b45309", "#facc15", "lamp"),
            new Seed("Drift Portable Speaker", "Audio", "89.00", 33,
                    "Waterproof Bluetooth speaker with 360° sound and a 12-hour battery.",
                    "#be123c", "#fb923c", "speaker"),
            new Seed("Summit Backpack", "Outdoors", "74.00", 18,
                    "28-litre weatherproof pack with a padded laptop sleeve.",
                    "#3f6212", "#a3e635", "backpack"),
            new Seed("Orbit Coffee Mug", "Home", "18.00", 120,
                    "Double-walled ceramic mug that keeps coffee hot for an hour.",
                    "#78350f", "#d97706", "mug"),
            new Seed("Vista 4K Monitor", "Computing", "399.00", 7,
                    "27-inch IPS panel with USB-C power delivery and a height-adjustable stand.",
                    "#111827", "#6366f1", "monitor"));

    private final ProductRepository repository;
    private final ProductService service;
    private final boolean enabled;

    public CatalogSeeder(AwsResourceInitializer resourcesReady, ProductRepository repository, ProductService service,
                         @Value("${cloudcart.seed:true}") boolean enabled) {
        this.repository = repository;
        this.service = service;
        this.enabled = enabled;
    }

    @Override
    public void afterSingletonsInstantiated() {
        if (!enabled || !repository.isEmpty()) {
            return;
        }
        log.info("Catalog is empty: seeding {} sample products", SEEDS.size());
        for (Seed s : SEEDS) {
            Product p = service.create(new ProductRequest(s.name(), s.description(), s.category(),
                    new BigDecimal(s.price()), s.stock()));
            service.attachImage(p.getId(), svg(s).getBytes(StandardCharsets.UTF_8), "image/svg+xml");
        }
    }

    private static String svg(Seed s) {
        return """
                <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 400 300" width="400" height="300">
                  <defs><linearGradient id="g" x1="0" y1="0" x2="1" y2="1">
                    <stop offset="0" stop-color="%s"/><stop offset="1" stop-color="%s"/>
                  </linearGradient></defs>
                  <rect width="400" height="300" fill="url(#g)"/>
                  <g fill="none" stroke="#fff" stroke-width="10" stroke-linecap="round" stroke-linejoin="round" opacity="0.92">%s</g>
                </svg>
                """.formatted(s.from(), s.to(), glyph(s.glyph()));
    }

    private static String glyph(String kind) {
        return switch (kind) {
            case "headphones" -> "<path d='M130 190v-40a70 70 0 0 1 140 0v40'/><rect x='115' y='180' width='35' height='55' rx='12'/><rect x='250' y='180' width='35' height='55' rx='12'/>";
            case "watch" -> "<rect x='155' y='105' width='90' height='100' rx='22'/><path d='M175 105V60h50v45M175 205v45h50v-45M200 135v25l15 10'/>";
            case "keyboard" -> "<rect x='90' y='105' width='220' height='100' rx='14'/><path d='M120 135h10M155 135h10M190 135h10M225 135h10M260 135h10M120 165h10M155 165h10M190 165h10M225 165h10M260 165h10M150 190h100'/>";
            case "lamp" -> "<path d='M160 95h80l25 60H135zM200 155v75M155 235h90'/>";
            case "speaker" -> "<rect x='145' y='70' width='110' height='165' rx='24'/><circle cx='200' cy='175' r='32'/><circle cx='200' cy='108' r='10'/>";
            case "backpack" -> "<path d='M140 120a60 60 0 0 1 120 0v115H140z'/><path d='M175 70h50M165 170h70v40h-70z'/>";
            case "mug" -> "<path d='M135 110h110v95a30 30 0 0 1-30 30h-50a30 30 0 0 1-30-30z'/><path d='M245 135h20a25 25 0 0 1 0 50h-20M175 65c-10 15 10 20 0 35M210 65c-10 15 10 20 0 35'/>";
            case "monitor" -> "<rect x='95' y='80' width='210' height='130' rx='10'/><path d='M200 210v30M160 245h80'/>";
            default -> "<circle cx='200' cy='150' r='60'/>";
        };
    }
}
