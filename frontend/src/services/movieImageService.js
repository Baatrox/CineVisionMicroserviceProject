import axios from "axios";

export class MovieImageService {

    apiUrl = "/api/movie/images/"
    
    addMovieImage(imageDto) {
        return axios.post(this.apiUrl + "add", imageDto);
    }
}