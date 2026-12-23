package com.karthick.pharmacy.ui;

import com.karthick.pharmacy.support.CsvResultExtension;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.Select;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** End-to-end Selenium tests: the real app is started on a random port and driven through Chrome. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:uitest;DB_CLOSE_DELAY=-1",
        "pharmacy.export-dir=target/test-exports"})
@ExtendWith(CsvResultExtension.class)
class PharmacyUiTest {

    @LocalServerPort
    int port;

    WebDriver driver;
    WebDriverWait wait;

    @BeforeEach
    void setUp() {
        ChromeOptions options = new ChromeOptions();
        if (!"false".equalsIgnoreCase(System.getProperty("headless"))) {
            options.addArguments("--headless=new");
        }
        options.addArguments("--window-size=1400,900", "--no-sandbox", "--disable-search-engine-choice-screen");
        driver = new ChromeDriver(options);   // Selenium Manager downloads the matching driver automatically
        driver.manage().timeouts().implicitlyWait(Duration.ofSeconds(3));
        wait = new WebDriverWait(driver, Duration.ofSeconds(10));
    }

    @AfterEach
    void tearDown() {
        if (driver != null) {
            driver.quit();
        }
    }

    // ---------- helpers ----------

    private String url(String path) {
        return "http://localhost:" + port + path;
    }

    private void login(String user, String pass) {
        driver.get(url("/login"));
        driver.findElement(By.id("username")).sendKeys(user);
        driver.findElement(By.id("password")).sendKeys(pass);
        driver.findElement(By.id("loginBtn")).click();
    }

    private void setValue(String id, String value) {
        WebElement el = driver.findElement(By.id(id));
        ((JavascriptExecutor) driver).executeScript("arguments[0].value = arguments[1];", el, value);
    }

    private String uniqueName(String prefix) {
        return prefix + "-" + System.currentTimeMillis();
    }

    private void addMedicine(String name, int qty) {
        driver.get(url("/medicines/new"));
        driver.findElement(By.id("name")).sendKeys(name);
        driver.findElement(By.id("category")).sendKeys("Test Category");
        driver.findElement(By.id("supplier")).sendKeys("Test Supplier");
        driver.findElement(By.id("price")).sendKeys("9.50");
        driver.findElement(By.id("quantity")).sendKeys(String.valueOf(qty));
        driver.findElement(By.id("reorderLevel")).sendKeys("5");
        setValue("expiryDate", "2030-12-31");
        driver.findElement(By.id("saveBtn")).click();
        wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("message")));
    }

    private int stockOf(String medicineName) {
        driver.get(url("/medicines?q=" + medicineName));
        By qty = By.xpath("//table[@id='medicineTable']//tr[td[normalize-space()='" + medicineName + "']]/td[contains(@class,'qty')]");
        return Integer.parseInt(driver.findElement(qty).getText().trim());
    }

    private void createPrescription(String medicineName, int qty) {
        driver.get(url("/prescriptions/new"));
        driver.findElement(By.id("patientName")).sendKeys("Test Patient");
        driver.findElement(By.id("doctorName")).sendKeys("Dr. Selenium");
        new Select(driver.findElement(By.id("medicineId0"))).selectByVisibleText(medicineName);
        driver.findElement(By.id("quantity0")).sendKeys(String.valueOf(qty));
        driver.findElement(By.id("saveBtn")).click();
        wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("status")));
    }

    // ---------- tests ----------

    @Test
    @DisplayName("UI01 - Admin can log in and sees the dashboard")
    void loginSuccess() {
        login("admin", "admin123");
        wait.until(ExpectedConditions.textToBe(By.id("pageTitle"), "Dashboard"));
        assertEquals("admin", driver.findElement(By.id("currentUser")).getText());
    }

    @Test
    @DisplayName("UI02 - Wrong password shows an error")
    void loginFailure() {
        login("admin", "wrong-password");
        assertTrue(driver.findElement(By.id("loginError")).isDisplayed());
    }

    @Test
    @DisplayName("UI03 - Protected pages redirect to login")
    void unauthenticatedRedirect() {
        driver.get(url("/medicines"));
        wait.until(ExpectedConditions.urlContains("/login"));
        assertTrue(driver.getCurrentUrl().contains("/login"));
    }

    @Test
    @DisplayName("UI04 - Add a medicine and see it in the list")
    void addMedicine() {
        login("admin", "admin123");
        String name = uniqueName("AddMed");
        addMedicine(name, 40);
        assertEquals(40, stockOf(name));
    }

    @Test
    @DisplayName("UI05 - Form validation blocks an empty medicine")
    void medicineValidation() {
        login("admin", "admin123");
        driver.get(url("/medicines/new"));
        driver.findElement(By.id("saveBtn")).click();
        assertTrue(driver.findElement(By.xpath("//span[@class='field-error'][contains(.,'Name is required')]")).isDisplayed());
    }

    @Test
    @DisplayName("UI06 - Search finds a medicine by name")
    void searchMedicine() {
        login("admin", "admin123");
        String name = uniqueName("SearchMed");
        addMedicine(name, 10);
        driver.get(url("/medicines"));
        driver.findElement(By.id("q")).sendKeys(name);
        driver.findElement(By.id("searchBtn")).click();
        assertTrue(driver.findElement(By.id("medicineTable")).getText().contains(name));
    }

    @Test
    @DisplayName("UI07 - Dispensing a prescription reduces stock")
    void dispenseReducesStock() {
        login("pharmacist", "pharma123");
        String name = uniqueName("DispMed");
        addMedicine(name, 50);
        createPrescription(name, 5);
        driver.findElement(By.id("dispenseBtn")).click();
        wait.until(ExpectedConditions.textToBe(By.id("status"), "DISPENSED"));
        assertEquals(45, stockOf(name));
    }

    @Test
    @DisplayName("UI08 - Dispensing is blocked when stock is insufficient")
    void dispenseBlockedOnLowStock() {
        login("pharmacist", "pharma123");
        String name = uniqueName("LowMed");
        addMedicine(name, 2);
        createPrescription(name, 5);
        driver.findElement(By.id("dispenseBtn")).click();
        wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("error")));
        assertTrue(driver.findElement(By.id("error")).getText().contains("Insufficient stock"));
        assertEquals("PENDING", driver.findElement(By.id("status")).getText());
        assertEquals(2, stockOf(name));
    }

    @Test
    @DisplayName("UI09 - Rejecting a prescription keeps stock unchanged")
    void rejectPrescription() {
        login("pharmacist", "pharma123");
        String name = uniqueName("RejMed");
        addMedicine(name, 30);
        createPrescription(name, 3);
        driver.findElement(By.id("rejectBtn")).click();
        wait.until(ExpectedConditions.textToBe(By.id("status"), "REJECTED"));
        assertEquals(30, stockOf(name));
    }

    @Test
    @DisplayName("UI10 - Pharmacist does not get delete buttons")
    void pharmacistCannotDelete() {
        login("pharmacist", "pharma123");
        driver.get(url("/medicines"));
        assertTrue(driver.findElements(By.className("deleteBtn")).isEmpty());
    }

    @Test
    @DisplayName("UI11 - Admin can delete a medicine")
    void adminCanDelete() {
        login("admin", "admin123");
        String name = uniqueName("DelMed");
        addMedicine(name, 5);
        driver.get(url("/medicines?q=" + name));
        driver.findElement(By.className("deleteBtn")).click();
        driver.switchTo().alert().accept();
        wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("message")));
        assertTrue(driver.findElement(By.id("message")).getText().contains("deleted"));
    }

    @Test
    @DisplayName("UI12 - Export creates the CSV files for Power BI")
    void exportCreatesCsvFiles() {
        login("admin", "admin123");
        driver.get(url("/reports"));
        driver.findElement(By.id("exportBtn")).click();
        wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("message")));
        assertTrue(driver.findElement(By.id("message")).getText().contains("Exported 3 files"));
        assertTrue(Files.exists(Path.of("target/test-exports/inventory.csv")));
        assertTrue(Files.exists(Path.of("target/test-exports/prescriptions.csv")));
        assertTrue(Files.exists(Path.of("target/test-exports/prescription_items.csv")));
    }
}
