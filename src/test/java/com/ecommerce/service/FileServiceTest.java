package com.ecommerce.service;

import com.ecommerce.dto.ImageUploadResponse;
import com.ecommerce.exception.ImageUploadException;
import com.ecommerce.exception.InvalidFileException;
import com.ecommerce.service.impl.FileServiceImpl;
import io.imagekit.client.ImageKitClient;
import io.imagekit.errors.ImageKitException;
import io.imagekit.models.files.FileUploadParams;
import io.imagekit.models.files.FileUploadResponse;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class FileServiceTest {

    private final ImageKitClient imageKitClient = mock(ImageKitClient.class, RETURNS_DEEP_STUBS);
    private final FileService fileService = new FileServiceImpl(imageKitClient);
    private final MockMultipartFile png = new MockMultipartFile("image", "photo", "image/png", new byte[]{1});

    @Test
    void uploadReturnsTheUrlAndFileId() {
        when(imageKitClient.files().upload(any(FileUploadParams.class))).thenReturn(FileUploadResponse.builder()
                .url("https://ik.imagekit.io/test/a.png")
                .fileId("file-1")
                .build());

        ImageUploadResponse response = fileService.uploadImage(png, "/products");

        assertThat(response).isEqualTo(new ImageUploadResponse("https://ik.imagekit.io/test/a.png", "file-1"));
        ArgumentCaptor<FileUploadParams> params = ArgumentCaptor.forClass(FileUploadParams.class);
        verify(imageKitClient.files()).upload(params.capture());
        assertThat(params.getValue().fileName()).endsWith(".png");
    }

    @Test
    void uploadRejectsFilesThatAreNotImages() {
        MockMultipartFile text = new MockMultipartFile("image", "a.txt", "text/plain", new byte[]{1});
        MockMultipartFile empty = new MockMultipartFile("image", "a.png", "image/png", new byte[0]);

        assertThatThrownBy(() -> fileService.uploadImage(text, "/products")).isInstanceOf(InvalidFileException.class);
        assertThatThrownBy(() -> fileService.uploadImage(empty, "/products")).isInstanceOf(InvalidFileException.class);
        verifyNoInteractions(imageKitClient);
    }

    @Test
    void uploadReportsAnImageKitFailure() {
        when(imageKitClient.files().upload(any(FileUploadParams.class)))
                .thenThrow(new ImageKitException("boom", null));

        assertThatThrownBy(() -> fileService.uploadImage(png, "/products"))
                .isInstanceOf(ImageUploadException.class);
    }
}
