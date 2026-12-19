package com.example.demo.global.security;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 컨트롤러 파라미터에 로그인한 회원 id(Long)를 주입한다.
 * <pre>
 * public ApiResponse&lt;...&gt; foo(@LoginMember Long memberId)
 * </pre>
 * 인증 정보가 없으면 401(A004).
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
public @interface LoginMember {
}
