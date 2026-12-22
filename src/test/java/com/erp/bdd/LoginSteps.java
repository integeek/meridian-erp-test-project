package com.erp.bdd;

import io.cucumber.java.en.And;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

public class LoginSteps {

    private static final String EMAIL = "input[name='username']";
    private static final String PASSWORD = "input[name='password']";
    private static final String ERROR = "div.bg-red-50";

    @Given("the application is launched and the login form is displayed")
    public void loginFormDisplayed() {
        Hooks.page.navigate(Hooks.BASE_URL + "/login");
        assertThat(Hooks.page.locator(EMAIL)).isVisible();
    }

    @When("I enter {string} in the email address field")
    public void enterEmail(String email) {
        Hooks.page.fill(EMAIL, email);
    }

    @And("I enter {string} in the password field")
    public void enterPassword(String password) {
        Hooks.page.fill(PASSWORD, password);
    }

    @And("I click on {string}")
    public void clickOn(String label) {
        Hooks.page.getByRole(
                com.microsoft.playwright.options.AriaRole.BUTTON,
                new com.microsoft.playwright.Page.GetByRoleOptions().setName(label)).click();
    }

    @Then("an error message {string} is displayed")
    public void errorDisplayed(String message) {
        assertThat(Hooks.page.locator(ERROR)).containsText(message);
    }

    @And("I remain on the login form")
    public void stillOnLoginForm() {
        assertThat(Hooks.page.locator(EMAIL)).isVisible();
        assertThat(Hooks.page).hasURL(java.util.regex.Pattern.compile(".*/login.*"));
    }
}