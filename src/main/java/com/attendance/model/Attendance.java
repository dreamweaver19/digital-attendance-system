package com.attendance.model;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

@Entity
public class Attendance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name="student_id")
    private Student student;

    private Long courseId;
    private String date;
    private String status;

    public Attendance(){}

    public Long getId(){ return id; }
    public void setId(Long id){ this.id=id; }

    public Student getStudent(){ return student; }
    public void setStudent(Student student){ this.student=student; }

    public Long getCourseId(){ return courseId; }
    public void setCourseId(Long courseId){ this.courseId=courseId; }

    public String getDate(){ return date; }
    public void setDate(String date){ this.date=date; }

    public String getStatus(){ return status; }
    public void setStatus(String status){ this.status=status; }
}