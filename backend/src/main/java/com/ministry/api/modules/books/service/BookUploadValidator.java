package com.ministry.api.modules.books.service;

import com.ministry.api.common.exception.BadRequestException;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

@Component
public class BookUploadValidator {

    private static final byte[] PNG_SIGNATURE = {
            (byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a
    };

    public void validateCover(MultipartFile file) {
        String extension = extension(file);
        byte[] content = bytes(file);
        boolean valid = switch (extension) {
            case "jpg", "jpeg" -> content.length >= 3
                    && (content[0] & 0xff) == 0xff
                    && (content[1] & 0xff) == 0xd8
                    && (content[2] & 0xff) == 0xff;
            case "png" -> startsWith(content, PNG_SIGNATURE);
            case "webp" -> content.length >= 12
                    && ascii(content, 0, "RIFF")
                    && ascii(content, 8, "WEBP");
            default -> false;
        };
        require(valid, "Cover must contain valid JPEG, PNG, or WebP file data");
        String mime = file.getContentType();
        require(mime != null && switch (extension) {
            case "jpg", "jpeg" -> mime.equalsIgnoreCase("image/jpeg");
            case "png" -> mime.equalsIgnoreCase("image/png");
            case "webp" -> mime.equalsIgnoreCase("image/webp");
            default -> false;
        }, "Cover content type does not match the file data");
    }

    public void validateEbook(MultipartFile file) {
        String extension = extension(file);
        byte[] content = bytes(file);
        String mime = file.getContentType();
        if ("pdf".equals(extension)) {
            require(content.length >= 5 && ascii(content, 0, "%PDF-"), "eBook is not a valid PDF file");
            require(mime != null && mime.equalsIgnoreCase("application/pdf"),
                    "eBook content type does not match the PDF file");
            return;
        }
        if ("epub".equals(extension)) {
            require(isEpub(content), "eBook is not a valid EPUB archive");
            require(mime != null && mime.equalsIgnoreCase("application/epub+zip"),
                    "eBook content type does not match the EPUB file");
            return;
        }
        throw new BadRequestException("eBook file must be a PDF or EPUB");
    }

    private boolean isEpub(byte[] content) {
        if (content.length < 4 || content[0] != 'P' || content[1] != 'K') {
            return false;
        }
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(content))) {
            ZipEntry first = zip.getNextEntry();
            if (first == null || !"mimetype".equals(first.getName())) {
                return false;
            }
            byte[] mimetype = zip.readNBytes(64);
            return "application/epub+zip".equals(new String(mimetype, java.nio.charset.StandardCharsets.US_ASCII));
        } catch (IOException ex) {
            throw new BadRequestException("Unable to validate the EPUB file");
        }
    }

    private byte[] bytes(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Uploaded file must not be empty");
        }
        try {
            return file.getBytes();
        } catch (IOException ex) {
            throw new BadRequestException("Unable to read uploaded file");
        }
    }

    private String extension(MultipartFile file) {
        String filename = StringUtils.cleanPath(file.getOriginalFilename() == null ? "" : file.getOriginalFilename());
        int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) {
            return "";
        }
        return filename.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private boolean startsWith(byte[] bytes, byte[] prefix) {
        if (bytes.length < prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if (bytes[i] != prefix[i]) {
                return false;
            }
        }
        return true;
    }

    private boolean ascii(byte[] bytes, int offset, String expected) {
        if (bytes.length < offset + expected.length()) {
            return false;
        }
        for (int i = 0; i < expected.length(); i++) {
            if (bytes[offset + i] != (byte) expected.charAt(i)) {
                return false;
            }
        }
        return true;
    }

    private void require(boolean valid, String message) {
        if (!valid) {
            throw new BadRequestException(message);
        }
    }
}
