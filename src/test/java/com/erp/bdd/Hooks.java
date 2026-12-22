package com.erp.bdd;

import com.microsoft.playwright.*;
import io.cucumber.java.After;
import io.cucumber.java.Before;

public class Hooks {

    static Playwright playwright;
    static Browser browser;
    static Page page;
    static final String BASE_URL =
            System.getProperty("baseUrl", "http://localhost:8080");

    @Before
    public void openBrowser() {
        playwright = Playwright.create();
        browser = playwright.chromium().launch(
                new BrowserType.LaunchOptions()
                        .setHeadless(!"false".equals(System.getProperty("headless"))));
        page = browser.newPage();
    }

    @After
    public void closeBrowser() {
        browser.close();
        playwright.close();
    }
}