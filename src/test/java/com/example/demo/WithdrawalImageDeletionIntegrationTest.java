package com.example.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.dto.auth.LoginResponse;
import com.example.demo.entity.community.CommunityComment;
import com.example.demo.entity.community.CommunityPost;
import com.example.demo.entity.community.CommunityTopic;
import com.example.demo.entity.group.ChatMessage;
import com.example.demo.entity.group.GroupMember;
import com.example.demo.entity.group.GroupRoom;
import com.example.demo.entity.member.Member;
import com.example.demo.entity.member.Provider;
import com.example.demo.entity.shouldibuy.CommentVisibility;
import com.example.demo.entity.shouldibuy.ShouldIBuyComment;
import com.example.demo.entity.shouldibuy.ShouldIBuyPost;
import com.example.demo.entity.shouldibuy.ShouldIBuyProduct;
import com.example.demo.entity.shouldibuy.ShouldIBuyType;
import com.example.demo.repository.member.MemberRepository;
import com.example.demo.service.auth.MemberAuthService;
import com.example.demo.service.auth.SocialProfile;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectsRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectsResponse;
import software.amazon.awssdk.services.s3.model.ObjectIdentifier;
import software.amazon.awssdk.services.s3.model.S3Exception;

/**
 * 탈퇴 후 S3 사진 삭제. 커밋 후에 지우므로 테스트 트랜잭션 없이 실제로 커밋한다 (이 클래스만 쓰는 컨텍스트 · 인메모리 DB).
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {"image.bucket=test-bucket", "image.public-base-url=https://cdn.test/"})
class WithdrawalImageDeletionIntegrationTest {

    private static final String CDN = "https://cdn.test/";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private MemberAuthService memberAuthService;
    @Autowired
    private MemberRepository memberRepository;
    @Autowired
    private TransactionTemplate transactionTemplate;
    @Autowired
    private EntityManager em;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @MockitoBean
    private S3Client s3Client;

    private LoginResponse loginA;
    private Long aId;
    private List<String> expectedKeys;

    @BeforeEach
    void setUp() {
        long suffix = System.nanoTime();
        loginA = memberAuthService.loginOrSignUp(new SocialProfile(Provider.KAKAO, "img-a-" + suffix, "사진", null));
        memberAuthService.loginOrSignUp(new SocialProfile(Provider.APPLE, "img-b-" + suffix, "남음", null));
        aId = memberRepository.findByProviderAndProviderId(Provider.KAKAO, "img-a-" + suffix).orElseThrow().getId();
        Long bId = memberRepository.findByProviderAndProviderId(Provider.APPLE, "img-b-" + suffix).orElseThrow().getId();
        String mine = "/" + aId + "/2026/12/30/";
        expectedKeys = List.of("should_i_buy" + mine + "product.png", "comment" + mine + "comment.png",
                "community" + mine + "post.png", "community" + mine + "comment.png",
                "profile" + mine + "profile.png");

        transactionTemplate.executeWithoutResult(status -> {
            Member a = em.find(Member.class, aId);
            Member b = em.find(Member.class, bId);
            jdbcTemplate.update("update member set profile_image_url = ? where id = ?",
                    CDN + "profile" + mine + "profile.png", aId);
            GroupRoom group = persist(GroupRoom.create("사진방", null, "IM" + (suffix % 100000)));
            persist(GroupMember.create(group, a));
            persist(GroupMember.create(group, b));
            // 채팅 사진은 메시지와 함께 남으므로 지우지 않는다
            persist(ChatMessage.image(group, a, CDN + "chat" + mine + "chat.png"));

            ShouldIBuyPost myPost = persist(ShouldIBuyPost.builder().author(a).type(ShouldIBuyType.BUY_OR_NOT)
                    .title("고민").closesAt(LocalDateTime.now().plusDays(1)).build());
            persist(ShouldIBuyProduct.create(myPost, "키보드", 1000, null,
                    List.of(CDN + "should_i_buy" + mine + "product.png"), 0));
            ShouldIBuyPost bPost = persist(ShouldIBuyPost.builder().author(b).type(ShouldIBuyType.BUY_OR_NOT)
                    .title("B 고민").closesAt(LocalDateTime.now().plusDays(1)).build());
            persist(ShouldIBuyComment.create(bPost, null, a, "댓글", CommentVisibility.ALL, null, null,
                    List.of(CDN + "comment" + mine + "comment.png")));

            // 다른 회원이 올린 사진 주소와 외부 주소는 지우지 않는다
            persist(CommunityPost.create(a, CommunityTopic.SAVING_TIP, "팁", "내용",
                    List.of(CDN + "community" + mine + "post.png", CDN + "community/" + bId + "/2026/12/30/b.png",
                            "https://other.example.com/x.png")));
            CommunityPost bCommunity = persist(CommunityPost.create(b, CommunityTopic.QUESTION, "질문", "내용", List.of()));
            persist(CommunityComment.create(bCommunity, null, a, null, List.of(CDN + "community" + mine + "comment.png")));
        });
    }

    @Test
    void 탈퇴가_커밋되면_내가_올린_사진만_S3_에서_지운다() throws Exception {
        given(s3Client.deleteObjects(any(DeleteObjectsRequest.class))).willReturn(DeleteObjectsResponse.builder().build());

        withdrawA();

        ArgumentCaptor<DeleteObjectsRequest> captor = ArgumentCaptor.forClass(DeleteObjectsRequest.class);
        verify(s3Client).deleteObjects(captor.capture());
        assertThat(captor.getValue().bucket()).isEqualTo("test-bucket");
        assertThat(captor.getValue().delete().objects()).extracting(ObjectIdentifier::key)
                .containsExactlyInAnyOrderElementsOf(expectedKeys);
    }

    @Test
    void S3_삭제가_실패해도_탈퇴는_성공한다() throws Exception {
        given(s3Client.deleteObjects(any(DeleteObjectsRequest.class)))
                .willThrow(S3Exception.builder().message("denied").build());

        withdrawA();

        verify(s3Client).deleteObjects(any(DeleteObjectsRequest.class));
        assertThat(memberRepository.findById(aId).orElseThrow().isWithdrawn()).isTrue();
        assertThat(jdbcTemplate.queryForObject("select count(*) from community_post where author_id = ?", Long.class,
                aId)).isZero();
    }

    private void withdrawA() throws Exception {
        mockMvc.perform(delete("/api/v1/members/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + loginA.accessToken()))
                .andExpect(status().isOk());
    }

    private <T> T persist(T entity) {
        em.persist(entity);
        return entity;
    }
}
