package com.angelseb.ventasinventarios.inventory.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.OneToOne;

import com.angelseb.ventasinventarios.catalog.entity.Product;
import com.angelseb.ventasinventarios.sales.entity.SaleItem;
import com.angelseb.ventasinventarios.users.entity.User;
import org.hibernate.annotations.Immutable;

import java.time.Instant;

@Entity
@Table(name = "inventory_movements")
@Immutable
public class InventoryMovement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sale_item_id", unique = true)
    private SaleItem saleItem;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private MovementType type;

    @Column(name = "quantity_delta", nullable = false)
    private int quantityDelta;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @Column(length = 250)
    private String reason;

    protected InventoryMovement() {
    }

    public InventoryMovement(Product product, User user, SaleItem saleItem, MovementType type,
                             int quantityDelta, Instant occurredAt, String reason) {
        this.product = product;
        this.user = user;
        this.saleItem = saleItem;
        this.type = type;
        this.quantityDelta = quantityDelta;
        this.occurredAt = occurredAt;
        this.reason = reason;
    }

    public Long getId() {
        return id;
    }

    public Product getProduct() {
        return product;
    }

    public User getUser() {
        return user;
    }

    public SaleItem getSaleItem() {
        return saleItem;
    }

    public MovementType getType() {
        return type;
    }

    public int getQuantityDelta() {
        return quantityDelta;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public String getReason() {
        return reason;
    }
}
