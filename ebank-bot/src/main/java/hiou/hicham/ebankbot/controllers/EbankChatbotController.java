package hiou.hicham.ebankbot.controllers;

import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import hiou.hicham.ebankbot.agents.EbankAIAgent;

@RestController
public class EbankChatbotController {
    private EbankAIAgent ebankAIAgent;

    public EbankChatbotController(EbankAIAgent ebankAIAgent) {
        this.ebankAIAgent = ebankAIAgent;
    }




    @GetMapping(value = "/chat", produces = "text/plain;charset=UTF-8")
    public ResponseEntity<String> chat(@RequestParam(name = "query", defaultValue = "Bonjour") String query) {
        try {
            return ResponseEntity.ok(ebankAIAgent.chat(new Prompt(query)));
        } catch (Exception e) {
            // Remonte la vraie cause (quota LLM épuisé, serveur MCP injoignable, ...) au front
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body("Assistant indisponible : " + e.getMessage());
        }
    }
}