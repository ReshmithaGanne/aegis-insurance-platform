package com.aegis.policy;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.validation.annotation.Validated;
@RestController @RequestMapping("/policies") @Validated
public class PolicyController {
 private final PolicyRepository repo;
 public PolicyController(PolicyRepository repo){this.repo=repo;}
 public record PolicyRequest(@NotBlank String policyNumber,@NotNull Long policyholderId,@NotBlank String policyType,@NotNull @DecimalMin("0.01") BigDecimal coverageAmount,@NotNull @DecimalMin("0.00") BigDecimal premiumAmount,@NotNull LocalDate startDate,@NotNull LocalDate endDate){}
 @PostMapping public ResponseEntity<Policy> create(@Valid @RequestBody PolicyRequest r){
  if(r.endDate().isBefore(r.startDate())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"End date must not precede start date");
  Policy p=new Policy(); p.policyNumber=r.policyNumber();p.policyholderId=r.policyholderId();p.policyType=r.policyType();p.coverageAmount=r.coverageAmount();p.premiumAmount=r.premiumAmount();p.startDate=r.startDate();p.endDate=r.endDate(); return ResponseEntity.status(201).body(repo.save(p));
 }
 @GetMapping public Page<Policy> list(@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size){return repo.findAll(PageRequest.of(Math.max(0,page),Math.min(100,Math.max(1,size)),Sort.by("id").descending()));}
 @GetMapping("/{id}") public Policy get(@PathVariable Long id){return repo.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Policy not found"));}
 @GetMapping("/number/{number}") public Policy number(@PathVariable String number){return repo.findByPolicyNumber(number).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Policy not found"));}
 @GetMapping("/{id}/validate") public Map<String,Object> validate(@PathVariable Long id,@RequestParam LocalDate incidentDate,@RequestParam BigDecimal amount){
  Policy p=get(id); boolean active="ACTIVE".equals(p.status)&&!incidentDate.isBefore(p.startDate)&&!incidentDate.isAfter(p.endDate)&&amount.compareTo(p.coverageAmount)<=0;
  return Map.of("valid",active,"policyId",p.id,"status",p.status,"coverageAmount",p.coverageAmount,"reason",active?"Policy valid for incident date and amount":"Policy inactive, outside dates, or claim exceeds coverage");
 }
 @PutMapping("/{id}") public Policy update(@PathVariable Long id,@Valid @RequestBody PolicyRequest r){Policy p=get(id);p.policyNumber=r.policyNumber();p.policyholderId=r.policyholderId();p.policyType=r.policyType();p.coverageAmount=r.coverageAmount();p.premiumAmount=r.premiumAmount();p.startDate=r.startDate();p.endDate=r.endDate();return repo.save(p);}
 @PatchMapping("/{id}/cancel") public Policy cancel(@PathVariable Long id){Policy p=get(id);p.status="CANCELLED";return repo.save(p);}
}