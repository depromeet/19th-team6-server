package com.example.demo.service.feedback;

import com.example.demo.dto.feedback.FeedbackRequest;
import com.example.demo.entity.feedback.Feedback;
import com.example.demo.repository.feedback.FeedbackRepository;
import com.example.demo.repository.member.MemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class FeedbackService {

    private final FeedbackRepository feedbackRepository;
    private final MemberRepository memberRepository;

    public void send(Long memberId, FeedbackRequest request) {
        feedbackRepository.save(Feedback.create(memberRepository.getReferenceById(memberId), request.type(),
                request.content()));
    }
}
