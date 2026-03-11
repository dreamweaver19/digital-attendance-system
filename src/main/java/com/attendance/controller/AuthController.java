package com.attendance.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import com.attendance.model.User;
import com.attendance.repository.UserRepository;
import com.attendance.security.JwtUtil;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@CrossOrigin("*")
public class AuthController {

@Autowired
private UserRepository repo;

@Autowired
private JwtUtil jwtUtil;

@PostMapping("/register")
public User register(@RequestBody User user){

return repo.save(user);

}

@PostMapping("/login")
public Map<String,String> login(@RequestBody User user){

User existing = repo.findByEmail(user.getEmail());

if(existing==null || !existing.getPassword().equals(user.getPassword())){
throw new RuntimeException("Invalid credentials");
}

String token = jwtUtil.generateToken(existing.getEmail());

Map<String,String> response = new HashMap<>();
response.put("token",token);

return response;

}

}