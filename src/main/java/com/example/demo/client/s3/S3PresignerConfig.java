package com.example.demo.client.s3;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

/**
 * 서명은 네트워크 없이 로컬에서 하므로 버킷 설정이 없어도 빈은 만든다.
 * 자격 증명은 발급 시점에 DefaultCredentialsProvider 가 찾는다 (운영: EC2 IAM 역할). 코드 · 설정 파일에 키를 두지 않는다.
 */
@Configuration
public class S3PresignerConfig {

    @Bean(destroyMethod = "close")
    public S3Presigner s3Presigner(ImageProperties imageProperties) {
        return S3Presigner.builder()
                .region(Region.of(imageProperties.region()))
                .credentialsProvider(DefaultCredentialsProvider.builder().build())
                .build();
    }

    /** 탈퇴한 회원의 사진 삭제용. 만들 때는 네트워크를 쓰지 않는다. */
    @Bean(destroyMethod = "close")
    public S3Client s3Client(ImageProperties imageProperties) {
        return S3Client.builder()
                .region(Region.of(imageProperties.region()))
                .credentialsProvider(DefaultCredentialsProvider.builder().build())
                .build();
    }
}
