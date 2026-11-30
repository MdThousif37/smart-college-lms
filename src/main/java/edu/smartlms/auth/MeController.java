package edu.smartlms.auth;

import edu.smartlms.user.UserRepository;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class MeController {
    private final UserRepository users;
    public MeController(UserRepository users){this.users=users;}
    @GetMapping("/me")
    public Map<String,Object> me(Authentication authentication){
        var user=users.findByEmail(authentication.getName()).orElseThrow();
        return Map.of("id",user.getId(),"name",user.getFullName(),"email",user.getEmail(),"role",user.getRole().name());
    }
}
