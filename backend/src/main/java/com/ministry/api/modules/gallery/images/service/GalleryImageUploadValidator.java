package com.ministry.api.modules.gallery.images.service;

import com.ministry.api.common.exception.BadRequestException;
import com.ministry.api.common.util.FileValidationUtils;
import com.ministry.api.config.AppProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.Locale;
import java.util.Set;

@Component
public class GalleryImageUploadValidator {

    private static final Set<String> EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp");
    private static final Set<String> CONTENT_TYPES = Set.of("image/jpeg", "image/png", "image/webp");
    private static final long MAX_IMAGE_PIXELS = 25_000_000L;

    private final AppProperties.StorageProperties storageProperties;

    public GalleryImageUploadValidator(AppProperties appProperties) {
        this.storageProperties = appProperties.storage();
    }

    public String validateAndGetOriginalFilename(MultipartFile file) {
        FileValidationUtils.validateUpload(
                file,
                storageProperties.maxFileSizeBytes(),
                EXTENSIONS.stream().toList(),
                CONTENT_TYPES.stream().toList()
        );

        String rawFilename = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        if (rawFilename.contains("..") || rawFilename.contains("/") || rawFilename.contains("\\")) {
            throw new BadRequestException("Image filename must not contain a path");
        }
        String cleaned = StringUtils.cleanPath(rawFilename).trim().replaceAll("[\\p{Cntrl}]", "_");
        if (cleaned.isBlank() || cleaned.length() > 255) {
            throw new BadRequestException("Image filename must contain at most 255 characters");
        }

        String extension = FileValidationUtils.extractExtension(cleaned);
        String contentType = file.getContentType().toLowerCase(Locale.ROOT);
        byte[] content;
        try {
            content = file.getBytes();
        } catch (IOException exception) {
            throw new BadRequestException("Unable to read uploaded image content");
        }

        String detectedType = detectType(content);
        if (!extensionMatches(extension, detectedType) || !contentType.equals(detectedType)) {
            throw new BadRequestException("Image extension, media type, and file content do not match");
        }
        validateImageContent(content, detectedType);
        return cleaned;
    }

    private String detectType(byte[] content) {
        if (content.length >= 3
                && (content[0] & 0xFF) == 0xFF
                && (content[1] & 0xFF) == 0xD8
                && (content[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if (content.length >= 8
                && (content[0] & 0xFF) == 0x89
                && content[1] == 'P' && content[2] == 'N' && content[3] == 'G'
                && (content[4] & 0xFF) == 0x0D && (content[5] & 0xFF) == 0x0A
                && (content[6] & 0xFF) == 0x1A && (content[7] & 0xFF) == 0x0A) {
            return "image/png";
        }
        if (content.length >= 12
                && content[0] == 'R' && content[1] == 'I' && content[2] == 'F' && content[3] == 'F'
                && content[8] == 'W' && content[9] == 'E' && content[10] == 'B' && content[11] == 'P') {
            long declaredLength = (content[4] & 0xFFL)
                    | ((content[5] & 0xFFL) << 8)
                    | ((content[6] & 0xFFL) << 16)
                    | ((content[7] & 0xFFL) << 24);
            boolean supportedChunk = content.length >= 16
                    && ((content[12] == 'V' && content[13] == 'P' && content[14] == '8' && content[15] == ' ')
                    || (content[12] == 'V' && content[13] == 'P' && content[14] == '8' && content[15] == 'L')
                    || (content[12] == 'V' && content[13] == 'P' && content[14] == '8' && content[15] == 'X'));
            if (declaredLength != content.length - 8L || !supportedChunk || !isValidWebp(content)) {
                throw new BadRequestException("Uploaded WebP image data is malformed or exceeds image limits");
            }
            return "image/webp";
        }
        throw new BadRequestException("Uploaded file content is not a supported image");
    }

    private boolean extensionMatches(String extension, String contentType) {
        return switch (contentType) {
            case "image/jpeg" -> extension.equals("jpg") || extension.equals("jpeg");
            case "image/png" -> extension.equals("png");
            case "image/webp" -> extension.equals("webp");
            default -> false;
        };
    }

    private void validateImageContent(byte[] content, String contentType) {
        if ("image/webp".equals(contentType)) {
            return;
        }
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(content))) {
            if (input == null) {
                throw new BadRequestException("Uploaded image data is malformed");
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new BadRequestException("Uploaded image data is malformed");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width <= 0 || height <= 0 || (long) width * height > MAX_IMAGE_PIXELS
                        || reader.read(0) == null) {
                    throw new BadRequestException("Image dimensions or image data are invalid");
                }
            } finally {
                reader.dispose();
            }
        } catch (IOException exception) {
            throw new BadRequestException("Uploaded image data is malformed");
        }
    }

    private boolean isValidWebp(byte[] content) {
        int chunkLength = littleEndianInt(content, 16);
        if (chunkLength < 0 || 20L + chunkLength > content.length) {
            return false;
        }

        long width;
        long height;
        if (content[15] == 'X') {
            if (chunkLength < 10) {
                return false;
            }
            width = 1L + unsigned24(content, 24);
            height = 1L + unsigned24(content, 27);
        } else if (content[15] == 'L') {
            if (chunkLength < 5 || (content[20] & 0xFF) != 0x2F) {
                return false;
            }
            long dimensions = littleEndianUnsignedInt(content, 21);
            width = 1 + (dimensions & 0x3FFFL);
            height = 1 + ((dimensions >>> 14) & 0x3FFFL);
        } else {
            if (chunkLength < 10
                    || (content[23] & 0xFF) != 0x9D
                    || (content[24] & 0xFF) != 0x01
                    || (content[25] & 0xFF) != 0x2A) {
                return false;
            }
            width = littleEndianInt(content, 26) & 0x3FFFL;
            height = littleEndianInt(content, 28) & 0x3FFFL;
        }
        return width > 0 && height > 0 && width * height <= MAX_IMAGE_PIXELS;
    }

    private int littleEndianInt(byte[] bytes, int offset) {
        return (bytes[offset] & 0xFF)
                | ((bytes[offset + 1] & 0xFF) << 8)
                | ((bytes[offset + 2] & 0xFF) << 16)
                | ((bytes[offset + 3] & 0xFF) << 24);
    }

    private long littleEndianUnsignedInt(byte[] bytes, int offset) {
        return Integer.toUnsignedLong(littleEndianInt(bytes, offset));
    }

    private long unsigned24(byte[] bytes, int offset) {
        return (bytes[offset] & 0xFFL)
                | ((bytes[offset + 1] & 0xFFL) << 8)
                | ((bytes[offset + 2] & 0xFFL) << 16);
    }
}
