package hiou.hicham.customerservice;

import hiou.hicham.customerservice.entities.Customer;
import hiou.hicham.customerservice.repository.CustomerRepository;
import hiou.hicham.customerservice.service.CustomerService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import java.util.List;

@SpringBootApplication
public class CustomerServiceApplication {

    public static void main(String[] args) {

        SpringApplication.run(CustomerServiceApplication.class, args);
    }

    @Bean
    CommandLineRunner commandLineRunner(CustomerService customerService, CustomerRepository repository) {
        return args -> {
            if (repository.count() > 0) return; // données persistées : on ne resème pas
            // clients de démonstration (mêmes personnes que les comptes Keycloak)
            List<String> names = List.of("Hicham Ouaouche", "Yassmine Ouaouche", "Aziz Ouaouche", "Hajar Rammache", "Youssef Gouttai");
            names.forEach(name -> {
                String email = name.toLowerCase().replace(' ', '.') + "@ebank.ma";
                customerService.saveCustomer(name, email);
            });
        };
    }

}
