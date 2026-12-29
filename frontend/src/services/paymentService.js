import axios from "axios";

export class PaymentService {

    apiUrl = "/api/movie/payments/"

    sendTicketDetail(ticketDetail) {
        return axios.post(this.apiUrl + "sendTicketDetail", ticketDetail);
    }
}