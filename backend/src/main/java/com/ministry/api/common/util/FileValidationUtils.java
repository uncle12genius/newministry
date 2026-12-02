package com.ministry.api.common.util;

import com.ministry.api.common.exception.BadRequestException;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

public final class FileValidationUtils {

    private static final Pattern SAFE_SUBDIRECTORY = Pattern.compile("^[a-zA-Z0-9/_-]+$");

    private FileValidationUtils() {}

    public static String extractExtension(String filename) {
        if (!StringUtils.hasText(filename)) {
            return "";
        }
        int dotIndex = filename.lastIndexOf('.');
        if (dotIndex < 0 || dotIndex == filename.length() - 1) {
            return "";
        }
        return filename.substring(dotIndex + 1).toLowerCase(Locale.ROOT);
    }

    public static String sanitizeSubDirectory(String subDirectory) {
        if (!StringUtils.hasText(subDirectory)) {
            return "general";
        }
        String trimmed = subDirectory.trim().replace('\\', '/');
        if (trimmed.contains("..") || trimmed.startsWith("/") || !SAFE_SUBDIRECTORY.matcher(trimmed).matches()) {
            throw new BadRequestException("Invalid storage subdirectory path");
        }
        return trimmed;
    }

    public static void validateUpload(
            MultipartFile file,
            long maxFileSizeBytes,
            List<String> allowedExtensions,
            List<String> allowedContentTypes
    ) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("File must not be empty");
        }
        if (file.getSize() > maxFileSizeBytes) {
            throw new BadRequestException("File size exceeds maximum limit of " + maxFileSizeBytes + " bytes");
        }

        String originalFilename = StringUtils.cleanPath(
                file.getOriginalFilename() != null ? file.getOriginalFilename() : ""
        );
        if (originalFilename.contains("..")) {
            throw new BadRequestException("Filename contains invalid path sequence");
        }

        String extension = extractExtension(originalFilename);
        if (!allowedExtensions.contains(extension)) {
            throw new BadRequestException("File extension '." + extension + "' is not permitted");
        }

        String contentType = file.getContentType();
        if (contentType == null || allowedContentTypes.stream().noneMatch(contentType::equalsIgnoreCase)) {
            throw new BadRequestException("File content type is not permitted");
        }
    }
}
