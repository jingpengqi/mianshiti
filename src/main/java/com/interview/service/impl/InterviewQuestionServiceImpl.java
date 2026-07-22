package com.interview.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.interview.entity.InterviewQuestion;
import com.interview.mapper.InterviewQuestionMapper;
import com.interview.service.InterviewQuestionService;
import org.springframework.stereotype.Service;

/**
 * 面试试题 Service 实现
 */
@Service
public class InterviewQuestionServiceImpl extends ServiceImpl<InterviewQuestionMapper, InterviewQuestion> implements InterviewQuestionService {
}
