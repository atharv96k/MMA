package in.master.moneymanager.service;

import in.master.moneymanager.dto.ExpenseDTO;
import in.master.moneymanager.dto.IncomeDTO;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ExcelServiceTest {

    private final ExcelService excelService = new ExcelService();

    @Test
    void writeIncomesShouldCreateWorkbookWithHeadersAndRows() throws Exception {
        IncomeDTO income = IncomeDTO.builder().name("Salary").categoryId(5L).categoryName("Work")
                .amount(new BigDecimal("5000")).date(LocalDate.of(2026, 12, 1)).build();
        ByteArrayOutputStream output = new ByteArrayOutputStream();

        excelService.writeIncomesToExcel(output, List.of(income));

        try (Workbook workbook = new XSSFWorkbook(new ByteArrayInputStream(output.toByteArray()))) {
            assertEquals("Incomes", workbook.getSheetAt(0).getSheetName());
            Row header = workbook.getSheetAt(0).getRow(0);
            assertEquals("S.No", header.getCell(0).getStringCellValue());
            assertEquals("Name", header.getCell(1).getStringCellValue());
            Row data = workbook.getSheetAt(0).getRow(1);
            assertEquals("Salary", data.getCell(1).getStringCellValue());
            assertEquals("Work", data.getCell(2).getStringCellValue());
            assertEquals(5000.0, data.getCell(3).getNumericCellValue());
        }
    }

    @Test
    void writeExpensesShouldCreateWorkbookWithHeadersAndRows() throws Exception {
        ExpenseDTO expense = ExpenseDTO.builder().name("Rent").categoryId(3L).categoryName("Housing")
                .amount(new BigDecimal("1500")).date(LocalDate.of(2026, 12, 2)).build();
        ByteArrayOutputStream output = new ByteArrayOutputStream();

        excelService.writeExpensesToExcel(output, List.of(expense));

        try (Workbook workbook = new XSSFWorkbook(new ByteArrayInputStream(output.toByteArray()))) {
            assertEquals("Expenses", workbook.getSheetAt(0).getSheetName());
            Row data = workbook.getSheetAt(0).getRow(1);
            assertEquals("Rent", data.getCell(1).getStringCellValue());
            assertEquals("Housing", data.getCell(2).getStringCellValue());
            assertEquals(1500.0, data.getCell(3).getNumericCellValue());
        }
    }

    @Test
    void emptyIncomeListShouldStillCreateHeaderOnlyWorkbook() throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();

        excelService.writeIncomesToExcel(output, List.of());

        try (Workbook workbook = new XSSFWorkbook(new ByteArrayInputStream(output.toByteArray()))) {
            assertEquals(1, workbook.getSheetAt(0).getPhysicalNumberOfRows());
        }
    }
}
