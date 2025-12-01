package com.pratik.bajajqualifier;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.Map;

@Component
public class GenerateWebhookRunner implements ApplicationRunner {

    @Autowired
    private RestTemplate restTemplate;

    @Override
    public void run(ApplicationArguments args) throws Exception {

        // STEP 1: POST request to generate webhook
        String url = "https://bfhldevapigw.healthrx.co.in/hiring/generateWebhook/JAVA";

        Map<String, String> req = new HashMap<>();
        req.put("name", "Pratik Kumar Jha");
        req.put("regNo", "22BCE7511");
        req.put("email", "YOUR_EMAIL_HERE@gmail.com");

        ResponseEntity<Map> response = restTemplate.postForEntity(url, req, Map.class);

        if (!response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
            System.out.println("Failed to generate webhook: " + response.getStatusCode());
            return;
        }

        String webhook = (String) response.getBody().get("webhook");
        String token = (String) response.getBody().get("accessToken");

        System.out.println("Webhook = " + webhook);
        System.out.println("Token = " + token);

        // STEP 2: SUBMIT final SQL query
        submitQuery(webhook, token);
    }

    private void submitQuery(String webhook, String token) {

        String finalQuery = """
SELECT 
    d.DEPARTMENT_NAME,
    p2.max_salary AS SALARY,
    CONCAT(e.FIRST_NAME, ' ', e.LAST_NAME) AS EMPLOYEE_NAME,
    TIMESTAMPDIFF(YEAR, e.DOB, CURDATE()) AS AGE
FROM (
    SELECT 
        e.DEPARTMENT,
        e.EMP_ID,
        MAX(p.AMOUNT) AS max_salary
    FROM EMPLOYEE e
    JOIN PAYMENTS p ON e.EMP_ID = p.EMP_ID
    WHERE DAY(p.PAYMENT_TIME) <> 1
    GROUP BY e.DEPARTMENT, e.EMP_ID
) p2
JOIN (
    SELECT 
        DEPARTMENT,
        MAX(max_sal) AS top_sal
    FROM (
        SELECT 
            e.DEPARTMENT,
            e.EMP_ID,
            MAX(p.AMOUNT) AS max_sal
        FROM EMPLOYEE e
        JOIN PAYMENTS p ON e.EMP_ID = p.EMP_ID
        WHERE DAY(p.PAYMENT_TIME) <> 1
        GROUP BY e.DEPARTMENT, e.EMP_ID
    ) x
    GROUP BY DEPARTMENT
) top_per_dept 
ON p2.DEPARTMENT = top_per_dept.DEPARTMENT AND p2.max_salary = top_per_dept.top_sal
JOIN EMPLOYEE e ON e.EMP_ID = p2.EMP_ID
JOIN DEPARTMENT d ON d.DEPARTMENT_ID = e.DEPARTMENT;
""";

        HttpHeaders headers = new HttpHeaders();
        headers.set("Authorization", token);
        headers.setContentType(MediaType.APPLICATION_JSON);

        Map<String, String> body = new HashMap<>();
        body.put("finalQuery", finalQuery);

        HttpEntity<Map<String, String>> entity = new HttpEntity<>(body, headers);

        try {
            ResponseEntity<String> resp = restTemplate.postForEntity(webhook, entity, String.class);
            System.out.println("Response: " + resp.getStatusCode());
            System.out.println("Body: " + resp.getBody());
        } catch (Exception ex) {
            System.out.println("Error submitting query: " + ex.getMessage());
        }
    }
}

