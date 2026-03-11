package com.attendance.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import com.attendance.repository.StudentRepository;
import com.attendance.repository.AttendanceRepository;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@CrossOrigin("*")
public class AdminController {

@Autowired
private StudentRepository studentRepo;

@Autowired
private AttendanceRepository attendanceRepo;

@GetMapping("/stats")
public Map<String,Object> stats(){

Map<String,Object> data = new HashMap<>();

data.put("totalStudents", studentRepo.count());
data.put("totalAttendance", attendanceRepo.count());

return data;

}

}