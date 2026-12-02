package com.ministry.api.modules.books.service;

import com.ministry.api.audit.AuditAction;
import com.ministry.api.audit.AuditLogService;
import com.ministry.api.audit.AuditTargetType;
import com.ministry.api.common.dto.PageResponse;
import com.ministry.api.common.exception.BadRequestException;
import com.ministry.api.common.exception.ConflictException;
import com.ministry.api.common.exception.ResourceNotFoundException;
import com.ministry.api.common.util.SlugUtils;
import com.ministry.api.modules.bookcategories.entity.BookCategory;
import com.ministry.api.modules.bookcategories.entity.BookCategoryStatus;
import com.ministry.api.modules.bookcategories.repository.BookCategoryRepository;
import com.ministry.api.modules.books.dto.BookResponse;
import com.ministry.api.modules.books.dto.CreateBookRequest;
import com.ministry.api.modules.books.dto.UpdateBookRequest;
import com.ministry.api.modules.books.dto.UpdateBookStatusRequest;
import com.ministry.api.modules.books.dto.UpdateBookStockRequest;
import com.ministry.api.modules.books.entity.Book;
import com.ministry.api.modules.books.entity.BookFormat;
import com.ministry.api.modules.books.entity.BookStatus;
import com.ministry.api.modules.books.mapper.BookMapper;
import com.ministry.api.modules.books.repository.BookRepository;
import com.ministry.api.modules.orders.repository.OrderItemRepository;
import com.ministry.api.modules.storage.FileStorageService;
import com.ministry.api.modules.storage.StoredFileDto;
import com.ministry.api.security.service.AuthenticatedUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@Service
public class BookServiceImpl implements BookService {

    private static final Logger log = LoggerFactory.getLogger(BookServiceImpl.class);

    private final BookRepository bookRepository;
    private final OrderItemRepository orderItemRepository;
    private final BookCategoryRepository categoryRepository;
    private final FileStorageService fileStorageService;
    private final BookUploadValidator uploadValidator;
    private final BookMapper mapper;
    private final AuditLogService auditLogService;

    public BookServiceImpl(
            BookRepository bookRepository,
            OrderItemRepository orderItemRepository,
            BookCategoryRepository categoryRepository,
            FileStorageService fileStorageService,
            BookUploadValidator uploadValidator,
            BookMapper mapper,
            AuditLogService auditLogService
    ) {
        this.bookRepository = bookRepository;
        this.orderItemRepository = orderItemRepository;
        this.categoryRepository = categoryRepository;
        this.fileStorageService = fileStorageService;
        this.uploadValidator = uploadValidator;
        this.mapper = mapper;
        this.auditLogService = auditLogService;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<BookResponse> listAdminBooks(
            String search, Long categoryId, BookFormat format, BookStatus status, int page, int size
    ) {
        PageRequest pageable = PageRequest.of(Math.max(0, page), Math.max(1, Math.min(size, 100)));
        Page<Book> books = bookRepository.searchAdmin(normalize(search), categoryId, format, status, pageable);
        return PageResponse.from(toResponsePage(books, pageable));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<BookResponse> listPublicBooks(
            String search, Long categoryId, BookFormat format, int page, int size
    ) {
        PageRequest pageable = PageRequest.of(Math.max(0, page), Math.max(1, Math.min(size, 100)));
        Page<Book> books = bookRepository.searchPublic(
                normalize(search), categoryId, format, BookStatus.PUBLISHED, BookCategoryStatus.ACTIVE, pageable
        );
        return PageResponse.from(toResponsePage(books, pageable));
    }

    @Override
    @Transactional(readOnly = true)
    public BookResponse getAdminBook(Long id) {
        return toResponse(findBook(id));
    }

    @Override
    @Transactional(readOnly = true)
    public BookResponse getPublicBook(String slug) {
        Book book = bookRepository.findPublishedBySlug(
                        slug, BookStatus.PUBLISHED, BookCategoryStatus.ACTIVE
                )
                .orElseThrow(() -> new ResourceNotFoundException("Published book not found"));
        return toResponse(book);
    }

    @Override
    @Transactional
    public BookResponse createBook(
            CreateBookRequest request, MultipartFile cover, MultipartFile ebook,
            AuthenticatedUser actor, String ipAddress
    ) {
        validateFormatAndStock(request.format(), request.availableQuantity());
        BookCategory category = findActiveCategory(request.categoryId());
        String name = request.name().trim();
        String slug = uniqueSlug(name, null);
        validateUploads(request.format(), cover, ebook);

        Book book = new Book();
        apply(book, name, request.description(), category, request.format(), request.price(),
                request.availableQuantity());
        book.setSlug(slug);
        book.setStatus(BookStatus.DRAFT);
        StoredFileDto coverFile = null;
        StoredFileDto ebookFile = null;
        try {
            coverFile = storeIfPresent(cover, "books/covers");
            ebookFile = storeIfPresent(ebook, "books/ebooks");
            if (coverFile != null) {
                book.setCoverImagePath(coverFile.storageKey());
            }
            if (ebookFile != null) {
                book.setEbookFilePath(ebookFile.storageKey());
            }
            book = bookRepository.saveAndFlush(book);
        } catch (RuntimeException ex) {
            cleanupAfterFailure(ex, coverFile, ebookFile);
            throw ex;
        }
        recordAudit(actor, AuditAction.BOOK_CREATED, book, "Created book " + name, ipAddress);
        return toResponse(book);
    }

    @Override
    @Transactional
    public BookResponse updateBook(
            Long id, UpdateBookRequest request, MultipartFile cover, MultipartFile ebook,
            AuthenticatedUser actor, String ipAddress
    ) {
        Book book = lockBook(id);
        if (book.getStatus() == BookStatus.ARCHIVED) {
            throw new ConflictException("Archived books cannot be updated");
        }
        validateFormatAndStock(request.format(), request.availableQuantity());
        BookCategory category = findActiveCategory(request.categoryId());
        String name = request.name().trim();
        String slug = uniqueSlug(name, id);
        validateUploads(request.format(), cover, ebook);

        if (book.getStatus() == BookStatus.PUBLISHED
                && request.format() == BookFormat.DIGITAL
                && ebook == null
                && book.getEbookFilePath() == null) {
            throw new ConflictException("A published digital book must have an eBook file");
        }

        String oldCover = book.getCoverImagePath();
        String oldEbook = book.getEbookFilePath();
        StoredFileDto coverFile = null;
        StoredFileDto ebookFile = null;
        try {
            coverFile = storeIfPresent(cover, "books/covers");
            ebookFile = storeIfPresent(ebook, "books/ebooks");
            apply(book, name, request.description(), category, request.format(), request.price(),
                    request.availableQuantity());
            book.setSlug(slug);
            if (coverFile != null) {
                book.setCoverImagePath(coverFile.storageKey());
            }
            if (ebookFile != null) {
                book.setEbookFilePath(ebookFile.storageKey());
            } else if (request.format() == BookFormat.PHYSICAL) {
                book.setEbookFilePath(null);
            }
            book = bookRepository.saveAndFlush(book);
        } catch (RuntimeException ex) {
            cleanupAfterFailure(ex, coverFile, ebookFile);
            throw ex;
        }
        if (coverFile != null && oldCover != null) {
            deleteAfterCommit(oldCover, id);
        }
        if ((ebookFile != null || request.format() == BookFormat.PHYSICAL)
                && oldEbook != null
                && !orderItemRepository.existsByEbookFilePathSnapshot(oldEbook)) {
            deleteAfterCommit(oldEbook, id);
        }
        recordAudit(actor, AuditAction.BOOK_UPDATED, book, "Updated book " + name, ipAddress);
        return toResponse(book);
    }

    @Override
    @Transactional
    public BookResponse updateStock(
            Long id, UpdateBookStockRequest request, AuthenticatedUser actor, String ipAddress
    ) {
        Book book = lockBook(id);
        if (book.getFormat() != BookFormat.PHYSICAL || book.getStatus() == BookStatus.ARCHIVED) {
            throw new ConflictException("Stock is managed only for non-archived physical books");
        }
        book.setAvailableQuantity(request.availableQuantity());
        book = bookRepository.save(book);
        recordAudit(actor, AuditAction.BOOK_STOCK_UPDATED, book, "Updated book stock", ipAddress);
        return toResponse(book);
    }

    @Override
    @Transactional
    public BookResponse updateStatus(
            Long id, UpdateBookStatusRequest request, AuthenticatedUser actor, String ipAddress
    ) {
        Book book = lockBook(id);
        if (book.getStatus() == BookStatus.ARCHIVED) {
            throw new ConflictException("Archived books cannot change publication status");
        }
        if (request.status() == BookStatus.ARCHIVED) {
            throw new BadRequestException("Use DELETE to archive a book");
        }
        if (request.status() == BookStatus.PUBLISHED
                && book.getFormat() == BookFormat.DIGITAL
                && book.getEbookFilePath() == null) {
            throw new ConflictException("A digital book must have a valid eBook file before publication");
        }
        book.setStatus(request.status());
        book = bookRepository.save(book);
        recordAudit(actor, AuditAction.BOOK_STATUS_CHANGED, book, "Changed book status to " + book.getStatus(), ipAddress);
        return toResponse(book);
    }

    @Override
    @Transactional
    public void archiveBook(Long id, AuthenticatedUser actor, String ipAddress) {
        Book book = lockBook(id);
        if (book.getStatus() == BookStatus.ARCHIVED) {
            return;
        }
        book.setStatus(BookStatus.ARCHIVED);
        bookRepository.save(book);
        recordAudit(actor, AuditAction.BOOK_ARCHIVED, book, "Archived book " + book.getName(), ipAddress);
    }

    @Override
    @Transactional(readOnly = true)
    public String getPublishedCoverStorageKey(String slug) {
        Book book = bookRepository.findPublishedBySlug(
                        slug, BookStatus.PUBLISHED, BookCategoryStatus.ACTIVE
                )
                .orElseThrow(() -> new ResourceNotFoundException("Published book not found"));
        if (book.getCoverImagePath() == null) {
            throw new ResourceNotFoundException("Book cover not found");
        }
        return book.getCoverImagePath();
    }

    private Page<BookResponse> toResponsePage(Page<Book> books, PageRequest pageable) {
        List<BookResponse> responses = books.getContent().stream().map(this::toResponse).toList();
        return new PageImpl<>(responses, pageable, books.getTotalElements());
    }

    private BookResponse toResponse(Book book) {
        String coverUrl = book.getCoverImagePath() == null
                ? null
                : "/api/v1/books/" + book.getSlug() + "/cover";
        return mapper.toResponse(book, coverUrl);
    }

    private void apply(
            Book book, String name, String description, BookCategory category,
            BookFormat format, java.math.BigDecimal price, Integer quantity
    ) {
        book.setName(name);
        book.setDescription(description);
        book.setCategory(category);
        book.setFormat(format);
        book.setPrice(price);
        book.setAvailableQuantity(format == BookFormat.PHYSICAL ? quantity : null);
    }

    private void validateFormatAndStock(BookFormat format, Integer quantity) {
        if (format == BookFormat.PHYSICAL && quantity == null) {
            throw new BadRequestException("Physical books require availableQuantity");
        }
        if (format == BookFormat.DIGITAL && quantity != null) {
            throw new BadRequestException("Digital books do not use stock tracking");
        }
    }

    private void validateUploads(BookFormat format, MultipartFile cover, MultipartFile ebook) {
        if (cover != null) {
            uploadValidator.validateCover(cover);
        }
        if (ebook != null) {
            if (format != BookFormat.DIGITAL) {
                throw new BadRequestException("eBook files can only be uploaded for digital books");
            }
            uploadValidator.validateEbook(ebook);
        }
    }

    private StoredFileDto storeIfPresent(MultipartFile file, String directory) {
        return file == null ? null : fileStorageService.store(file, directory);
    }

    private void cleanupAfterFailure(RuntimeException failure, StoredFileDto... files) {
        for (StoredFileDto file : files) {
            if (file != null) {
                try {
                    fileStorageService.delete(file.storageKey());
                } catch (RuntimeException cleanupFailure) {
                    failure.addSuppressed(cleanupFailure);
                }
            }
        }
    }

    private void deleteAfterCommit(String storageKey, Long bookId) {
        Runnable cleanup = () -> {
            try {
                fileStorageService.delete(storageKey);
            } catch (RuntimeException ex) {
                log.error("Failed to remove replaced asset for book id {}", bookId, ex);
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    cleanup.run();
                }
            });
        } else {
            cleanup.run();
        }
    }

    private BookCategory findActiveCategory(Long id) {
        BookCategory category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Book category not found"));
        if (category.getStatus() != BookCategoryStatus.ACTIVE) {
            throw new ConflictException("Books can only be assigned to active categories");
        }
        return category;
    }

    private Book findBook(Long id) {
        return bookRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Book not found"));
    }

    private Book lockBook(Long id) {
        return bookRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Book not found"));
    }

    private String uniqueSlug(String name, Long excludedId) {
        String baseSlug = SlugUtils.toSlug(name);
        if (baseSlug.isBlank()) {
            throw new BadRequestException("Book name cannot produce a valid URL slug");
        }
        String candidate = baseSlug;
        int suffix = 2;
        while (excludedId == null
                ? bookRepository.existsBySlug(candidate)
                : bookRepository.existsBySlugAndIdNot(candidate, excludedId)) {
            candidate = baseSlug + "-" + suffix++;
        }
        return candidate;
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private void recordAudit(
            AuthenticatedUser actor,
            AuditAction action,
            Book book,
            String summary,
            String ipAddress
    ) {
        auditLogService.record(
                actor.getId(),
                actor.getUsername(),
                action,
                AuditTargetType.BOOK,
                book.getId().toString(),
                summary,
                Map.of(
                        "name", book.getName(),
                        "slug", book.getSlug(),
                        "format", book.getFormat().name(),
                        "status", book.getStatus().name()
                ),
                ipAddress
        );
    }
}
