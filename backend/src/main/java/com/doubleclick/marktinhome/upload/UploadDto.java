package com.doubleclick.marktinhome.upload;

public record UploadDto(long id, String url, String contentType, long sizeBytes) {
    static UploadDto from(Upload u) {
        return new UploadDto(u.getId(), u.getUrl(), u.getContentType(), u.getSizeBytes());
    }
}
