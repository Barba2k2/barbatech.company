package com.githisotry.barbatech.company.service;

import com.githisotry.barbatech.company.model.AuthorDaily;
import com.githisotry.barbatech.company.model.AuthorSummary;
import com.githisotry.barbatech.company.model.CommitRecord;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

@Service
public class ExportService {

    private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_OFFSET_DATE_TIME

    public byte[] toCsvSummary(List<AuthorSummary> summaries) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()
             CSVPrinter printer = new CSVPrinter(new java.io.OutputStreamWriter(out, StandardCharsets.UTF_8),
                     CSVFormat.DEFAULT.withHeader("authorKey","firstCommit","lastCommit","totalCommits","totalSessions","estimatedHours","activeDays","avgHoursPerActiveDay"))) {
            for (AuthorSummary s : summaries) {
                printer.printRecord(s.authorKey(), ISO.format(s.firstCommit()), ISO.format(s.lastCommit()),
                        s.totalCommits(), s.totalSessions(), s.estimatedHours(), s.activeDays(), s.avgHoursPerActiveDay())
            }
            printer.flush()
            return out.toByteArray()
        } catch (IOException e) {
            throw new UncheckedIOException(e)
        }
    }

    public byte[] toCsvCommits(List<CommitRecord> commits) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()
             CSVPrinter printer = new CSVPrinter(new java.io.OutputStreamWriter(out, StandardCharsets.UTF_8),
                     CSVFormat.DEFAULT.withHeader("repo","sha","authorKey","authorLogin","authorName","authorEmail","authorDate","messageShort","isMerge"))) {
            for (CommitRecord c : commits) {
                printer.printRecord(c.repo(), c.sha(), c.authorKey(), c.authorLogin(), c.authorName(), c.authorEmail(),
                        ISO.format(c.authorDate()), c.messageShort(), c.isMerge())
            }
            printer.flush()
            return out.toByteArray()
        } catch (IOException e) {
            throw new UncheckedIOException(e)
        }
    }

    public byte[] toCsvSessions(List<com.githisotry.barbatech.company.model.WorkSession> sessions) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()
             CSVPrinter printer = new CSVPrinter(new java.io.OutputStreamWriter(out, StandardCharsets.UTF_8),
                     CSVFormat.DEFAULT.withHeader("authorKey","start","end","durationHours","commitsInSession"))) {
            for (var s : sessions) {
                printer.printRecord(s.authorKey(), ISO.format(s.start()), ISO.format(s.end()), s.durationHours(), s.commitsInSession())
            }
            printer.flush()
            return out.toByteArray()
        } catch (IOException e) {
            throw new UncheckedIOException(e)
        }
    }

    public byte[] toXlsxSummary(List<AuthorSummary> summaries, Map<String, List<AuthorDaily>> daily, List<CommitRecord> commits) {
        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            // Styles
            CellStyle header = wb.createCellStyle()
            Font bold = wb.createFont(); bold.setBold(true); header.setFont(bold)
            DataFormat df = wb.createDataFormat()
            CellStyle num2 = wb.createCellStyle(); num2.setDataFormat(df.getFormat("0.00"))

            // Sheet 1 - Resumo por Autor
            XSSFSheet s1 = wb.createSheet("Resumo por Autor")
            addHeader(s1, header, "authorKey","firstCommit","lastCommit","totalCommits","totalSessions","estimatedHours","activeDays","avgHoursPerActiveDay")
            int r = 1
            for (AuthorSummary s : summaries) {
                Row row = s1.createRow(r++)
                int c = 0
                row.createCell(c++).setCellValue(s.authorKey())
                row.createCell(c++).setCellValue(ISO.format(s.firstCommit()))
                row.createCell(c++).setCellValue(ISO.format(s.lastCommit()))
                row.createCell(c++).setCellValue(s.totalCommits())
                row.createCell(c++).setCellValue(s.totalSessions())
                Cell h = row.createCell(c++); h.setCellValue(s.estimatedHours()); h.setCellStyle(num2)
                row.createCell(c++).setCellValue(s.activeDays())
                Cell a = row.createCell(c++); a.setCellValue(s.avgHoursPerActiveDay()); a.setCellStyle(num2)
            }
            freezeAndAutosize(s1, 8)

            // Sheet 2 - Diário
            XSSFSheet s2 = wb.createSheet("Diário")
            addHeader(s2, header, "authorKey","date","hours","sessions")
            r = 1
            for (var e : daily.entrySet()) {
                for (AuthorDaily d : e.getValue()) {
                    Row row = s2.createRow(r++)
                    int c = 0
                    row.createCell(c++).setCellValue(d.authorKey())
                    row.createCell(c++).setCellValue(d.date().toString())
                    Cell h = row.createCell(c++); h.setCellValue(d.hours()); h.setCellStyle(num2)
                    row.createCell(c++).setCellValue(d.sessions())
                }
            }
            freezeAndAutosize(s2, 4)

            // Sheet 3 - Commits
            XSSFSheet s3 = wb.createSheet("Commits")
            addHeader(s3, header, "repo","sha","authorKey","authorLogin","authorName","authorEmail","authorDate","messageShort","isMerge")
            r = 1
            for (CommitRecord c : commits) {
                Row row = s3.createRow(r++)
                int i = 0
                row.createCell(i++).setCellValue(c.repo())
                row.createCell(i++).setCellValue(c.sha())
                row.createCell(i++).setCellValue(c.authorKey())
                row.createCell(i++).setCellValue(c.authorLogin() == null ? "" : c.authorLogin())
                row.createCell(i++).setCellValue(c.authorName() == null ? "" : c.authorName())
                row.createCell(i++).setCellValue(c.authorEmail() == null ? "" : c.authorEmail())
                row.createCell(i++).setCellValue(ISO.format(c.authorDate()))
                row.createCell(i++).setCellValue(c.messageShort())
                row.createCell(i++).setCellValue(c.isMerge())
            }
            freezeAndAutosize(s3, 9)

            try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                wb.write(out)
                return out.toByteArray()
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e)
        }
    }

    private static void addHeader(XSSFSheet sheet, CellStyle style, String... headers) {
        Row row = sheet.createRow(0)
        for (int i = 0; i < headers.length; i++) {
            Cell cell = row.createCell(i)
            cell.setCellValue(headers[i])
            cell.setCellStyle(style)
        }
    }

    private static void freezeAndAutosize(XSSFSheet sheet, int cols) {
        sheet.createFreezePane(0,1)
        for (int i = 0; i < cols; i++) sheet.autoSizeColumn(i)
    }
}
