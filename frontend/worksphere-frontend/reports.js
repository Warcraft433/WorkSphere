async function downloadEmployeeReport() {
    const btn = document.getElementById('btnEmpReport');
    btn.disabled = true;
    btn.innerHTML = '<i class="fa-solid fa-spinner fa-spin"></i> Generating...';

    try {
        const response = await fetchWithAuth('/reports/employees/export');
        await downloadFile(response, 'employees_report.csv');
        showToast("Report downloaded successfully!", "success");

    } catch (error) {
        showToast(error.message, "error");
    } finally {
        btn.disabled = false;
        btn.innerHTML = '<i class="fa-solid fa-download"></i> Download CSV';
    }
}

function showToast(message, type="success") {
    const toast = document.getElementById('toast');
    toast.textContent = message;
    toast.style.background = type === "error" ? "#e03131" : "#2b8a3e"; 
    toast.className = "toast show";
    setTimeout(() => { toast.className = toast.className.replace("show", ""); }, 3000);
}
