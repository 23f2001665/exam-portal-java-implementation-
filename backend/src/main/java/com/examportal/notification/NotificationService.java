package com.examportal.notification;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;

import com.examportal.notification.ReportQueries.Reminder;
import com.examportal.user.User;
import com.examportal.user.UserRepository;
import com.examportal.user.UserRole;

/**
 * Emails: a daily reminder to students with an examination tomorrow, a monthly activity report
 * to the admin, and each student's result when an examination's results are published. Building
 * a message is separate from sending it so the content can be tested without a mail server.
 */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);
    private static final Duration JOB_CLAIM_TTL = Duration.ofDays(2);
    private static final DateTimeFormatter MONTH_LABEL = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);

    private final ReportQueries queries;
    private final UserRepository users;
    private final MailService mailService;
    private final SpringTemplateEngine templates;
    private final StringRedisTemplate redis;
    private final Clock clock;

    public NotificationService(ReportQueries queries, UserRepository users, MailService mailService,
            SpringTemplateEngine templates, StringRedisTemplate redis, Clock clock) {
        this.redis = redis;
        this.queries = queries;
        this.users = users;
        this.mailService = mailService;
        this.templates = templates;
        this.clock = clock;
    }

    /** Runs at the time set by {@code app.jobs.daily-reminder-cron} (08:00 by default). */
    @Scheduled(cron = "${app.jobs.daily-reminder-cron}", zone = "${app.timezone}")
    public void sendDailyReminders() {
        LocalDate today = LocalDate.now(clock);
        if (!claim("daily-reminder:" + today)) {
            return;
        }
        List<OutgoingMail> mails = buildDailyReminders(today.plusDays(1));
        long sent = mails.stream().filter(mailService::send).count();
        log.info("Daily reminders: {} of {} sent", sent, mails.size());
    }

    /** Runs on the first day of every month, by default at 06:00, and reports on the previous month. */
    @Scheduled(cron = "${app.jobs.monthly-report-cron}", zone = "${app.timezone}")
    public void sendMonthlyReport() {
        YearMonth month = YearMonth.now(clock).minusMonths(1);
        if (claim("monthly-report:" + month)) {
            buildMonthlyReport(month).ifPresent(mailService::send);
        }
    }

    /** Emails every evaluated student of an examination their marks and remarks. Runs in the background. */
    @Async
    public void sendResultsPublished(Long examinationId) {
        List<OutgoingMail> mails = buildResultMails(examinationId);
        long sent = mails.stream().filter(mailService::send).count();
        log.info("Result notifications for examination {}: {} of {} sent", examinationId, sent, mails.size());
    }

    public List<OutgoingMail> buildResultMails(Long examinationId) {
        return queries.resultsOf(examinationId).stream().map(result -> {
            Context context = new Context(Locale.ENGLISH);
            context.setVariable("result", result);
            return new OutgoingMail(result.studentEmail(), "Results published - " + result.examinationName(),
                    templates.process("mail/result-published", context));
        }).toList();
    }

    /**
     * Every backend instance runs the scheduler, so each run is claimed in Redis first and only
     * the instance that wins the claim sends the emails.
     */
    private boolean claim(String job) {
        return Boolean.TRUE.equals(redis.opsForValue().setIfAbsent("exam:job:" + job, "claimed", JOB_CLAIM_TTL));
    }

    /** One message per student who has at least one active booking on the given date. */
    public List<OutgoingMail> buildDailyReminders(LocalDate examinationDate) {
        Map<String, List<Reminder>> byStudent = new LinkedHashMap<>();
        for (Reminder reminder : queries.remindersFor(examinationDate)) {
            byStudent.computeIfAbsent(reminder.studentEmail(), email -> new ArrayList<>()).add(reminder);
        }

        List<OutgoingMail> mails = new ArrayList<>();
        byStudent.forEach((email, reminders) -> {
            Context context = new Context(Locale.ENGLISH);
            context.setVariable("studentName", reminders.getFirst().studentName());
            context.setVariable("examinations", reminders);
            mails.add(new OutgoingMail(email, "Your examinations for tomorrow",
                    templates.process("mail/daily-reminder", context)));
        });
        return mails;
    }

    /** The report goes to the first admin account; empty if there is none. */
    public Optional<OutgoingMail> buildMonthlyReport(YearMonth month) {
        Optional<User> admin = users.findFirstByRoleOrderByIdAsc(UserRole.ADMIN);
        if (admin.isEmpty()) {
            log.warn("Monthly report skipped: no admin account exists");
            return Optional.empty();
        }
        String label = month.format(MONTH_LABEL);
        Context context = new Context(Locale.ENGLISH);
        context.setVariable("month", label);
        context.setVariable("report", queries.monthlyReport(month));
        return Optional.of(new OutgoingMail(admin.get().getEmail(), "Monthly examination report - " + label,
                templates.process("mail/monthly-report", context)));
    }
}
