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
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(EbankChatbotController.class);
    private EbankAIAgent ebankAIAgent;

    public EbankChatbotController(EbankAIAgent ebankAIAgent) {
        this.ebankAIAgent = ebankAIAgent;
    }




    @GetMapping(value = "/chat", produces = "text/plain;charset=UTF-8")
    public ResponseEntity<String> chat(@RequestParam(name = "query", defaultValue = "Bonjour") String query) {
        RuntimeException last = null;
        // Une coupure reseau passagere (modele de langage ou serveur MCP) ne doit pas gacher la question : une relance
        for (int attempt = 1; attempt <= 2; attempt++) {
            try {
                return ResponseEntity.ok(ebankAIAgent.chat(new Prompt(query)));
            } catch (RuntimeException e) {
                last = e;
                log.warn("Assistant IA : tentative {} en echec ({})", attempt, e.getMessage());
                if (attempt == 1) pause(600);
            }
        }
        log.error("Assistant IA indisponible apres 2 tentatives", last);
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                .body("L'assistant n'a pas pu joindre le modele de langage ou les services de la banque ("
                        + last.getMessage() + "). Verifiez la connexion internet puis reessayez.");
    }

    private static void pause(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
