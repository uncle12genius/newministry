package com.ministry.api.modules.orders.delivery.controller;

import com.ministry.api.modules.orders.delivery.service.EbookDeliveryService;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.core.io.Resource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("${app.api.base-path}/downloads/ebooks")
public class EbookDownloadController {

    private final EbookDeliveryService ebookDeliveryService;

    public EbookDownloadController(EbookDeliveryService ebookDeliveryService) {
        this.ebookDeliveryService = ebookDeliveryService;
    }

    @GetMapping("/{token}")
    @Operation(summary = "Download an entitled eBook using a secure expiring link")
    public ResponseEntity<Resource> download(@PathVariable String token) {
        EbookDeliveryService.DownloadedEbook ebook = ebookDeliveryService.download(token);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(ebook.contentType()))
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        org.springframework.http.ContentDisposition.attachment()
                                .filename(ebook.filename(), StandardCharsets.UTF_8)
                                .build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .header("Referrer-Policy", "no-referrer")
                .body(ebook.resource());
    }
}
