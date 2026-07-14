package com.resumepro.config;

import com.resumepro.entity.Application;
import com.resumepro.entity.JobListing;
import com.resumepro.entity.ModelConfig;
import com.resumepro.entity.Resume;
import com.resumepro.entity.User;
import com.resumepro.repository.ApplicationRepository;
import com.resumepro.repository.JobListingRepository;
import com.resumepro.repository.ModelConfigRepository;
import com.resumepro.repository.ResumeRepository;
import com.resumepro.repository.UserRepository;
import com.resumepro.security.AesEncryptionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 数据初始化器
 * <p>
 * 应用启动时检查数据库是否为空，若为空则插入测试数据，便于开发与演示。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    /** 用户仓库 */
    private final UserRepository userRepository;

    /** 简历仓库 */
    private final ResumeRepository resumeRepository;

    /** 投递记录仓库 */
    private final ApplicationRepository applicationRepository;

    /** 职位列表仓库 */
    private final JobListingRepository jobListingRepository;

    /** 模型配置仓库 */
    private final ModelConfigRepository modelConfigRepository;

    /** 密码编码器 */
    private final PasswordEncoder passwordEncoder;

    /** AES 加密服务 */
    private final AesEncryptionService aesEncryptionService;

    /** 密码 Pepper */
    @Value("${app.security.password-pepper}")
    private String pepper;

    /** 是否跳过数据初始化（测试环境可设置为 true） */
    @Value("${app.test.skip-data-init:false}")
    private boolean skipDataInit;

    @Override
    public void run(String... args) {
        if (skipDataInit) {
            log.info("测试环境，跳过数据初始化");
            return;
        }
        // 检查 users 表是否为空
        if (userRepository.count() > 0) {
            log.info("数据库已存在数据，跳过初始化");
            return;
        }

        log.info("开始初始化测试数据...");
        initUsers();
        log.info("测试数据初始化完成");
    }

    /**
     * 初始化用户及相关数据
     */
    private void initUsers() {
        // ========== 1. 个人版用户 ==========
        User personalUser = new User();
        personalUser.setUuid(UUID.randomUUID().toString());
        personalUser.setUsername("personal_user");
        personalUser.setEmail(aesEncryptionService.encrypt("personal@resumepro.com"));
        personalUser.setEmailHash(aesEncryptionService.hash("personal@resumepro.com"));
        personalUser.setPhone(aesEncryptionService.encrypt("13900139000"));
        personalUser.setPhoneHash(aesEncryptionService.hash("13900139000"));
        personalUser.setPassword(passwordEncoder.encode("Demo@2026" + pepper));
        personalUser.setRole("ROLE_PERSONAL_USER");
        personalUser.setEdition("personal");
        personalUser.setStatus("active");
        personalUser = userRepository.save(personalUser);
        log.info("创建个人版用户: id={}, username={}", personalUser.getId(), personalUser.getUsername());

        // ========== 2. 简历 ==========
        Resume resume1 = new Resume();
        resume1.setUuid(UUID.randomUUID().toString());
        resume1.setUserId(personalUser.getId());
        resume1.setTitle("张三-Java后端工程师简历");
        resume1.setContent("{\"basic\":{\"name\":\"张三\",\"phone\":\"138****8888\",\"email\":\"zhangsan@example.com\"},\"education\":[{\"school\":\"某大学\",\"major\":\"计算机科学\",\"degree\":\"本科\"}],\"experience\":[{\"company\":\"某互联网公司\",\"position\":\"Java开发工程师\",\"duration\":\"2022-2025\"}]}");
        resume1.setTargetPosition("Java 后端工程师");
        resume1.setTargetIndustry("互联网");
        resume1.setOverallScore(82);
        resume1.setSource("qa_created");
        resume1 = resumeRepository.save(resume1);

        Resume resume2 = new Resume();
        resume2.setUuid(UUID.randomUUID().toString());
        resume2.setUserId(personalUser.getId());
        resume2.setTitle("张三-全栈工程师简历");
        resume2.setContent("{\"basic\":{\"name\":\"张三\",\"phone\":\"138****8888\",\"email\":\"zhangsan@example.com\"},\"education\":[{\"school\":\"某大学\",\"major\":\"计算机科学\",\"degree\":\"本科\"}],\"experience\":[{\"company\":\"某科技公司\",\"position\":\"全栈工程师\",\"duration\":\"2023-2025\"}]}");
        resume2.setTargetPosition("全栈工程师");
        resume2.setTargetIndustry("互联网");
        resume2.setOverallScore(78);
        resume2.setSource("upload");
        resumeRepository.save(resume2);
        log.info("创建简历: 2 份, userId={}", personalUser.getId());

        // ========== 3. 投递记录（不同状态） ==========
        createApplication(personalUser.getId(), resume1.getId(), "阿里巴巴", "Java 后端工程师", "互联网", "杭州", "25-40K", "boss", "applied");
        createApplication(personalUser.getId(), resume1.getId(), "腾讯", "高级 Java 工程师", "互联网", "深圳", "30-50K", "lagou", "viewed");
        createApplication(personalUser.getId(), resume1.getId(), "字节跳动", "后端开发工程师", "互联网", "北京", "28-45K", "liepin", "interviewing");
        createApplication(personalUser.getId(), resume2.getId(), "美团", "全栈工程师", "互联网", "北京", "25-40K", "zhilian", "interviewing");
        createApplication(personalUser.getId(), resume2.getId(), "京东", "高级全栈工程师", "互联网", "北京", "30-50K", "boss", "offer");
        createApplication(personalUser.getId(), resume1.getId(), "网易", "Java 开发工程师", "互联网", "杭州", "20-35K", "lagou", "rejected");
        createApplication(personalUser.getId(), resume2.getId(), "百度", "全栈开发工程师", "互联网", "北京", "25-40K", "referral", "applied");
        createApplication(personalUser.getId(), resume1.getId(), "小米", "后端工程师", "互联网", "北京", "22-38K", "manual", "pending");
        log.info("创建投递记录: 8 条, userId={}", personalUser.getId());

        // ========== 4. 职位（不同类别和地点） ==========
        createJob("boss", "阿里巴巴", "Java 后端工程师", "互联网", "杭州", 25000, 40000, "3-5年", "本科", "10000人以上", "已上市", "Java/Spring/MySQL", true);
        createJob("lagou", "腾讯", "高级 Java 工程师", "互联网", "深圳", 30000, 50000, "5-10年", "本科", "10000人以上", "已上市", "Java/微服务/分布式", true);
        createJob("liepin", "字节跳动", "后端开发工程师", "互联网", "北京", 28000, 45000, "3-5年", "本科", "10000人以上", "D轮及以上", "Go/Java/分布式", true);
        createJob("zhilian", "美团", "全栈工程师", "互联网", "北京", 25000, 40000, "3-5年", "本科", "10000人以上", "已上市", "Java/Vue/MySQL", false);
        createJob("boss", "京东", "高级全栈工程师", "互联网", "北京", 30000, 50000, "5-10年", "本科", "10000人以上", "已上市", "Java/React/分布式", true);
        log.info("创建职位: 5 条");

        // ========== 5. 模型配置 ==========
        ModelConfig modelConfig = new ModelConfig();
        modelConfig.setUserId(personalUser.getId());
        modelConfig.setProvider("openai");
        modelConfig.setModelName("gpt-4o-mini");
        modelConfig.setFallbackModel("gpt-3.5-turbo");
        modelConfig.setTemperature(0.30);
        modelConfig.setMaxTokens(2000);
        modelConfig.setTopP(0.90);
        modelConfig.setFrequencyPenalty(0.00);
        modelConfig.setStreamOutput(true);
        modelConfig.setContextMemory(true);
        modelConfig.setMemoryRounds(3);
        modelConfig.setAutoRetry(true);
        modelConfig.setRetryCount(2);
        modelConfig.setSystemPrompt("你是一位专业的简历优化助手，请根据用户需求提供专业建议。");
        modelConfig.setIsActive(true);
        modelConfigRepository.save(modelConfig);
        log.info("创建模型配置: userId={}", personalUser.getId());

        // API 密钥必须由用户在本地配置，初始化过程不写入任何示例密钥。
        log.info("跳过 API 密钥初始化: userId={}", personalUser.getId());
    }

    /**
     * 创建投递记录
     */
    private void createApplication(Long userId, Long resumeId, String company, String position,
                                   String category, String location, String salaryRange,
                                   String channel, String status) {
        Application app = new Application();
        app.setUuid(UUID.randomUUID().toString());
        app.setUserId(userId);
        app.setCompany(company);
        app.setPosition(position);
        app.setCategory(category);
        app.setLocation(location);
        app.setSalaryRange(salaryRange);
        app.setAppliedDate(LocalDate.now().minusDays((long) (Math.random() * 30)));
        app.setChannel(channel);
        app.setResumeId(resumeId);
        app.setCurrentStatus(status);
        applicationRepository.save(app);
    }

    /**
     * 创建职位
     */
    private void createJob(String platform, String company, String position, String category,
                          String location, Integer salaryMin, Integer salaryMax,
                          String experienceReq, String educationReq, String companySize,
                          String companyStage, String description, Boolean hrActive) {
        JobListing job = new JobListing();
        job.setUuid(UUID.randomUUID().toString());
        job.setPlatform(platform);
        job.setCompany(company);
        job.setPosition(position);
        job.setCategory(category);
        job.setLocation(location);
        job.setSalaryMin(salaryMin);
        job.setSalaryMax(salaryMax);
        job.setExperienceReq(experienceReq);
        job.setEducationReq(educationReq);
        job.setCompanySize(companySize);
        job.setCompanyStage(companyStage);
        job.setJobDescription(description);
        job.setHrActive(hrActive);
        job.setPublishedAt(LocalDateTime.now().minusDays((long) (Math.random() * 7)));
        job.setIsFiltered(false);
        jobListingRepository.save(job);
    }

}
