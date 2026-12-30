package com.example.demo.client.s3;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectsRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectsResponse;
import software.amazon.awssdk.services.s3.model.ObjectIdentifier;
import software.amazon.awssdk.services.s3.model.S3Exception;

class S3ImageDeleterTest {

    private final S3Client s3Client = mock(S3Client.class);
    private final S3ImageDeleter deleter = new S3ImageDeleter(s3Client,
            new ImageProperties("bucket", null, "https://cdn.test"));

    @Test
    void 키를_중복_없이_DeleteObjects_로_지운다() {
        given(s3Client.deleteObjects(any(DeleteObjectsRequest.class))).willReturn(DeleteObjectsResponse.builder().build());

        deleter.deleteAll(List.of("chat/1/a.png", "chat/1/b.png", "chat/1/a.png"));

        ArgumentCaptor<DeleteObjectsRequest> captor = ArgumentCaptor.forClass(DeleteObjectsRequest.class);
        verify(s3Client).deleteObjects(captor.capture());
        assertThat(captor.getValue().bucket()).isEqualTo("bucket");
        assertThat(captor.getValue().delete().objects()).extracting(ObjectIdentifier::key)
                .containsExactly("chat/1/a.png", "chat/1/b.png");
    }

    @Test
    void 천_개씩_나눠서_지운다() {
        given(s3Client.deleteObjects(any(DeleteObjectsRequest.class))).willReturn(DeleteObjectsResponse.builder().build());

        deleter.deleteAll(IntStream.range(0, 2001).mapToObj(i -> "chat/1/" + i + ".png").toList());

        verify(s3Client, times(3)).deleteObjects(any(DeleteObjectsRequest.class));
    }

    @Test
    void S3_가_실패해도_예외를_던지지_않는다() {
        given(s3Client.deleteObjects(any(DeleteObjectsRequest.class)))
                .willThrow(S3Exception.builder().message("denied").build());

        assertThatCode(() -> deleter.deleteAll(List.of("chat/1/a.png"))).doesNotThrowAnyException();
    }

    @Test
    void 버킷_설정이_없으면_건너뛴다() {
        new S3ImageDeleter(s3Client, new ImageProperties(null, null, null)).deleteAll(List.of("chat/1/a.png"));

        verifyNoInteractions(s3Client);
    }
}
