Feature: Authentication

  # AUTH-02
  Scenario: Login with an invalid email is rejected
    Given the application is launched and the login form is displayed
    When I enter "a@a.fr" in the email address field
    And I enter "Admin@1234" in the password field
    And I click on "Sign in"
    Then an error message "Invalid email or password. Please try again." is displayed
    And I remain on the login form