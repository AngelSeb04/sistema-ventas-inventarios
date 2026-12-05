package com.angelseb.ventasinventarios.sales.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

import com.angelseb.ventasinventarios.users.entity.User;
import org.hibernate.annotations.Immutable;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "sales")
@Immutable
public class Sale {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "sold_at", nullable = false)
    private Instant soldAt;

    @Column(name = "total_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal totalAmount;

    protected Sale() {
    }

    public Sale(User user, Instant soldAt, BigDecimal totalAmount) {
        this.user = user;
        this.soldAt = soldAt;
        this.totalAmount = totalAmount;
    }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public Instant getSoldAt() {
        return soldAt;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }
}
