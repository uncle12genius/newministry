package com.ministry.api.modules.orders.entity;

import com.ministry.api.modules.books.entity.Book;
import com.ministry.api.modules.books.entity.BookFormat;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "order_items")
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private Order order;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "book_id", nullable = false)
    private Book book;

    @Column(name = "book_name_snapshot", nullable = false, length = 200)
    private String bookNameSnapshot;

    @Column(name = "book_slug_snapshot", nullable = false, length = 220)
    private String bookSlugSnapshot;

    @Enumerated(EnumType.STRING)
    @Column(name = "book_format_snapshot", nullable = false, length = 20)
    private BookFormat bookFormatSnapshot;

    @Column(name = "ebook_file_path_snapshot", length = 300)
    private String ebookFilePathSnapshot;

    @Column(name = "unit_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal unitPrice;

    @Column(name = "quantity", nullable = false)
    private int quantity;

    @Column(name = "line_total", nullable = false, precision = 12, scale = 2)
    private BigDecimal lineTotal;

    public OrderItem() {}

    public Long getId() { return id; }
    public Order getOrder() { return order; }
    public void setOrder(Order order) { this.order = order; }
    public Book getBook() { return book; }
    public void setBook(Book book) { this.book = book; }
    public String getBookNameSnapshot() { return bookNameSnapshot; }
    public void setBookNameSnapshot(String bookNameSnapshot) { this.bookNameSnapshot = bookNameSnapshot; }
    public String getBookSlugSnapshot() { return bookSlugSnapshot; }
    public void setBookSlugSnapshot(String bookSlugSnapshot) { this.bookSlugSnapshot = bookSlugSnapshot; }
    public BookFormat getBookFormatSnapshot() { return bookFormatSnapshot; }
    public void setBookFormatSnapshot(BookFormat bookFormatSnapshot) { this.bookFormatSnapshot = bookFormatSnapshot; }
    public String getEbookFilePathSnapshot() { return ebookFilePathSnapshot; }
    public void setEbookFilePathSnapshot(String ebookFilePathSnapshot) {
        this.ebookFilePathSnapshot = ebookFilePathSnapshot;
    }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }
    public BigDecimal getLineTotal() { return lineTotal; }
    public void setLineTotal(BigDecimal lineTotal) { this.lineTotal = lineTotal; }
}
