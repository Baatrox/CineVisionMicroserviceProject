import axios from "axios"

export class CategoryService{
    apiUrl = "/api/movie/categories/"

    getall() {
        return axios.get(this.apiUrl + "getall")
    }
}