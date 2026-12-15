package com.slop.orot.domain.problem.service;

import com.slop.orot.domain.company.entity.Company;
import com.slop.orot.domain.company.entity.CompanyStatus;
import com.slop.orot.domain.company.repository.CompanyRepository;
import com.slop.orot.domain.field.entity.Field;
import com.slop.orot.domain.field.repository.FieldRepository;
import com.slop.orot.domain.problem.dto.company.ProblemAnalyzeRequest;
import com.slop.orot.domain.problem.dto.company.ProblemAnalyzeResponse;
import com.slop.orot.domain.problem.support.ProblemAnalysisPromptBuilder;
import com.slop.orot.domain.problem.support.ProblemAnalysisResultValidator;
import com.slop.orot.global.exception.BusinessException;
import com.slop.orot.global.exception.ErrorCode;
import com.slop.orot.infra.ai.LlmException;
import com.slop.orot.infra.ai_external.StructuredChatClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.Semaphore;

@Slf4j
@Service
public class ProblemAnalysisService {

    private final CompanyRepository companyRepository;
    private final FieldRepository fieldRepository;
    private final StructuredChatClient structuredChatClient;
    private final ProblemAnalysisPromptBuilder promptBuilder;
    private final ProblemAnalysisResultValidator resultValidator;

    private final String model;

    // 동시에 AI를 기다릴 수 있는 자리
    private final Semaphore slots;

    public ProblemAnalysisService(CompanyRepository companyRepository,
                                  FieldRepository fieldRepository,
                                  StructuredChatClient structuredChatClient,
                                  ProblemAnalysisPromptBuilder promptBuilder,
                                  ProblemAnalysisResultValidator resultValidator,
                                  @Value("${external-ai.problem-analysis.model}") String model,
                                  @Value("${external-ai.problem-analysis.max-concurrent}") int maxConcurrent) {
        this.companyRepository = companyRepository;
        this.fieldRepository = fieldRepository;
        this.structuredChatClient = structuredChatClient;
        this.promptBuilder = promptBuilder;
        this.resultValidator = resultValidator;
        this.model = model;
        this.slots = new Semaphore(maxConcurrent);
    }

    /**
     * 작성 중인 문제를 AI에게 보내 분야와 태그를 추천받는다. 아무것도 저장하지 않는다.
     *
     * @param memberId 로그인한 회원 ID
     * @param request  제목, 상황, 요구사항
     * @return 추천 분야와 태그
     * @throws BusinessException 동시 호출 제한을 넘었을 때, 기업 정보가 없거나 승인되지 않은 기업일 때, 추천에 실패했을 때
     */
    // AI의 답을 기다리는 동안 DB 트랜잭션을 잡지 않도록 @Transactional을 붙이지 않는다
    public ProblemAnalyzeResponse analyze(Long memberId, ProblemAnalyzeRequest request) {
        // DB 연결을 쓰기 전에 자리부터 확인한다. 없으면 기다리지 않고 바로 실패시킨다
        if (!slots.tryAcquire()) {
            log.warn("문제 분야·태그 추천 동시 호출 제한 초과");
            throw new BusinessException(ErrorCode.PROBLEM_ANALYSIS_FAILED);
        }

        try {
            // 로그인한 회원의 기업 정보 조회
            Company company = companyRepository.findByMember_MemberId(memberId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.COMPANY_NOT_FOUND));

            // 승인된 기업만 사용할 수 있다
            if (company.getProcessStatus() != CompanyStatus.APPROVED) {
                throw new BusinessException(ErrorCode.COMPANY_NOT_APPROVED);
            }

            // AI가 고를 수 있는 분야 이름을 DB에서 가져온다
            List<String> fieldNames = fieldRepository.findAll().stream()
                    .map(Field::getFieldName)
                    .toList();

            // AI의 답을 검사하고, 쓸 값이 남지 않으면 실패로 처리한다
            return resultValidator.validate(askAi(fieldNames, request), fieldNames)
                    .orElseThrow(() -> new BusinessException(ErrorCode.PROBLEM_ANALYSIS_FAILED));
        } finally {
            // 성공하든 거부되든 실패하든 자리를 반납한다
            slots.release();
        }
    }

    /**
     * 지시문과 입력을 만들어 AI에게 묻는다.
     *
     * @param fieldNames 고를 수 있는 분야 이름
     * @param request    제목, 상황, 요구사항
     * @return 검사하기 전의 AI 답
     * @throws BusinessException AI 호출에 실패했을 때
     */
    private ProblemAnalyzeResponse askAi(List<String> fieldNames, ProblemAnalyzeRequest request) {
        try {
            return structuredChatClient.call(model,
                    promptBuilder.systemPrompt(fieldNames),
                    promptBuilder.userPrompt(request),
                    ProblemAnalyzeResponse.class).entity();
        } catch (LlmException e) {
            log.warn("문제 분야·태그 추천 실패", e);
            throw new BusinessException(ErrorCode.PROBLEM_ANALYSIS_FAILED);
        }
    }
}
