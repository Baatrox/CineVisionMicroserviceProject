import axios from "axios";

export class UserService {

    apiUrl = "/api/user/users/"

    addCustomer(customer) {
        return axios.post(this.apiUrl + "add", customer);
    }

    login(loginDto) {
        return axios.post("/api/user/auth/login", loginDto);
    }
}